package net.azisaba.legacyworld.trim

import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.DataInput
import java.io.DataInputStream
import java.io.DataOutput
import java.io.DataOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.util.logging.Logger
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream
import kotlin.io.path.isDirectory
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name

/**
 * 旧方式(データパックの独自ディメンション legacyworld:<名前>)で起動したときに各ワールドの level.dat に
 * 書き込まれたディメンション定義を取り除く。残っていると、そのディメンションが毎回ワールドとして読み込まれ続ける。
 *
 * ブートストラップ時点では net.minecraft のクラスを使えないため、level.dat (gzip NBT) を最小限の実装で読み書きする。
 * 書き換える前に level.dat.legacyworld-backup を作る。
 */
object LevelDatCleanup {
    private const val PREFIX = CaveTrimPack.NAMESPACE + ":"

    fun run(worldContainer: Path, logger: Logger) {
        if (!worldContainer.isDirectory()) return
        for (dir in worldContainer.listDirectoryEntries()) {
            val levelDat = dir.resolve("level.dat")
            if (!dir.isDirectory() || !Files.isRegularFile(levelDat)) continue
            try {
                clean(levelDat, logger)
            } catch (e: Exception) {
                logger.warning("${dir.name}/level.dat の確認に失敗しました (変更していません): $e")
            }
        }
    }

    internal fun clean(levelDat: Path, logger: Logger) {
        val (rootName, root) = DataInputStream(BufferedInputStream(GZIPInputStream(Files.newInputStream(levelDat)))).use { input ->
            val type = input.readByte().toInt()
            require(type == TAG_COMPOUND) { "root is not a compound" }
            input.readUTF() to readPayload(input, TAG_COMPOUND) as Compound
        }
        val dimensions = root.child("Data")?.child("WorldGenSettings")?.child("dimensions") ?: return
        val removed = dimensions.entries.keys.filter { it.startsWith(PREFIX) }
        if (removed.isEmpty()) return

        Files.copy(levelDat, levelDat.resolveSibling("level.dat.legacyworld-backup"), StandardCopyOption.REPLACE_EXISTING)
        removed.forEach { dimensions.entries.remove(it) }
        val tmp = levelDat.resolveSibling("level.dat.legacyworld-tmp")
        DataOutputStream(BufferedOutputStream(GZIPOutputStream(Files.newOutputStream(tmp)))).use { out ->
            out.writeByte(TAG_COMPOUND)
            out.writeUTF(rootName)
            writePayload(out, TAG_COMPOUND, root)
        }
        Files.move(tmp, levelDat, StandardCopyOption.REPLACE_EXISTING)
        logger.info("${levelDat.parent.name}/level.dat から旧ディメンション定義を削除しました: ${removed.joinToString()} (バックアップ: level.dat.legacyworld-backup)")
    }

    /* ---- 最小限の NBT 実装 ---- */

    private const val TAG_END = 0
    private const val TAG_LIST = 9
    internal const val TAG_COMPOUND = 10

    /** リストは要素型を保持するために使う */
    internal class NbtList(val elementType: Int, val values: MutableList<Any>)

    internal fun readPayload(input: DataInput, type: Int): Any = when (type) {
        1 -> input.readByte()
        2 -> input.readShort()
        3 -> input.readInt()
        4 -> input.readLong()
        5 -> input.readFloat()
        6 -> input.readDouble()
        7 -> ByteArray(input.readInt()).also { input.readFully(it) }
        8 -> input.readUTF()
        TAG_LIST -> {
            val elementType = input.readByte().toInt()
            val size = input.readInt()
            NbtList(elementType, MutableList(size) { readPayload(input, elementType) })
        }
        TAG_COMPOUND -> {
            val map = LinkedHashMap<String, TypedValue>()
            while (true) {
                val t = input.readByte().toInt()
                if (t == TAG_END) break
                val name = input.readUTF()
                map[name] = TypedValue(t, readPayload(input, t))
            }
            Compound(map)
        }
        11 -> IntArray(input.readInt()) { input.readInt() }
        12 -> LongArray(input.readInt()) { input.readLong() }
        else -> error("unknown NBT tag type $type")
    }

    internal class TypedValue(val type: Int, val value: Any)

    /** 要素の型を保持したコンパウンド (書き戻しで型を失わないため) */
    internal class Compound(val entries: LinkedHashMap<String, TypedValue>) {
        fun child(key: String): Compound? = entries[key]?.value as? Compound
    }

    internal fun writePayload(out: DataOutput, type: Int, value: Any) {
        when (type) {
            1 -> out.writeByte((value as Byte).toInt())
            2 -> out.writeShort((value as Short).toInt())
            3 -> out.writeInt(value as Int)
            4 -> out.writeLong(value as Long)
            5 -> out.writeFloat(value as Float)
            6 -> out.writeDouble(value as Double)
            7 -> (value as ByteArray).let { out.writeInt(it.size); out.write(it) }
            8 -> out.writeUTF(value as String)
            TAG_LIST -> (value as NbtList).let { list ->
                out.writeByte(list.elementType)
                out.writeInt(list.values.size)
                list.values.forEach { writePayload(out, list.elementType, it) }
            }
            TAG_COMPOUND -> {
                for ((name, tv) in (value as Compound).entries) {
                    out.writeByte(tv.type)
                    out.writeUTF(name)
                    writePayload(out, tv.type, tv.value)
                }
                out.writeByte(TAG_END)
            }
            11 -> (value as IntArray).let { a -> out.writeInt(a.size); a.forEach { out.writeInt(it) } }
            12 -> (value as LongArray).let { a -> out.writeInt(a.size); a.forEach { out.writeLong(it) } }
            else -> error("unknown NBT tag type $type")
        }
    }
}
