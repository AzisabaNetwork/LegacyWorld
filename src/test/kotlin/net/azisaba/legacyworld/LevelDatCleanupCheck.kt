package net.azisaba.legacyworld

import net.azisaba.legacyworld.trim.LevelDatCleanup
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.logging.Logger
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * LevelDatCleanup の検証: 実在の level.dat に legacyworld:test ディメンションを足してから掃除し、
 * 中身(非圧縮 NBT)が元とバイト単位で一致することを確かめる。 LevelDatCleanupCheck <level.dat> <作業ディレクトリ>
 */
fun main(args: Array<String>) {
    val src = Path.of(args[0])
    val work = Path.of(args[1]).also { Files.createDirectories(it) }
    val original = GZIPInputStream(Files.newInputStream(src)).readBytes()

    // 読んで、legacyworld:test を追加して書く
    val input = DataInputStream(original.inputStream())
    input.readByte()
    val name = input.readUTF()
    val root = LevelDatCleanup.readPayload(input, LevelDatCleanup.TAG_COMPOUND) as LevelDatCleanup.Compound
    val dims = root.child("Data")!!.child("WorldGenSettings")!!.child("dimensions")!!
    println("dimensions: ${dims.entries.keys}")
    dims.entries["legacyworld:test"] = dims.entries["minecraft:overworld"]!!
    val target = work.resolve("level.dat")
    DataOutputStream(GZIPOutputStream(Files.newOutputStream(target))).use { out ->
        out.writeByte(LevelDatCleanup.TAG_COMPOUND)
        out.writeUTF(name)
        LevelDatCleanup.writePayload(out, LevelDatCleanup.TAG_COMPOUND, root)
    }

    LevelDatCleanup.clean(target, Logger.getLogger("check"))
    val cleaned = GZIPInputStream(Files.newInputStream(target)).readBytes()
    println("original=${original.size} bytes, cleaned=${cleaned.size} bytes, identical=${original.contentEquals(cleaned)}")
    println("backup exists=${Files.exists(work.resolve("level.dat.legacyworld-backup"))}")
}
