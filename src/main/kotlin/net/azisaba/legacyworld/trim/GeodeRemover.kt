package net.azisaba.legacyworld.trim

import org.bukkit.Material
import org.bukkit.World
import org.bukkit.generator.BlockPopulator
import org.bukkit.generator.LimitedRegion
import org.bukkit.generator.WorldInfo
import java.util.Random

/**
 * アメジストジオードを石に置き換えるポピュレーター(洞窟除去ワールド用)。
 *
 * ジオードは装飾段階で「中心のチャンク」から周囲 1 チャンク以内に書き込まれ、その直後にこのポピュレーターが同じチャンクで呼ばれる。
 * そこで自チャンク内のアメジストを起点に、つながったジオードの殻をたどって全体(隣接チャンク部分も含む)を石にし、
 * 殻の内側の空洞も埋める。
 */
object GeodeRemover : BlockPopulator() {
    // ジオードは最下層+6 〜 Y=30 に置かれ、半径は最大で十数ブロック
    private const val SCAN_TOP = 50
    private const val MAX_BLOCKS = 20000

    /** ジオードを構成するブロック (方解石・滑らかな玄武岩は外殻) */
    private val SHELL = setOf(
        Material.AMETHYST_BLOCK, Material.BUDDING_AMETHYST, Material.CALCITE, Material.SMOOTH_BASALT,
        Material.AMETHYST_CLUSTER, Material.LARGE_AMETHYST_BUD, Material.MEDIUM_AMETHYST_BUD, Material.SMALL_AMETHYST_BUD,
    )

    /** 探索の起点にするのはジオードにしか無いブロックだけ (方解石は山頂の地表にもある) */
    private val SEED = setOf(Material.AMETHYST_BLOCK, Material.BUDDING_AMETHYST)

    private val NEIGHBORS = arrayOf(
        intArrayOf(1, 0, 0), intArrayOf(-1, 0, 0), intArrayOf(0, 1, 0),
        intArrayOf(0, -1, 0), intArrayOf(0, 0, 1), intArrayOf(0, 0, -1),
    )

    override fun populate(worldInfo: WorldInfo, random: Random, chunkX: Int, chunkZ: Int, region: LimitedRegion) {
        val sx = chunkX shl 4
        val sz = chunkZ shl 4
        val minY = worldInfo.minHeight
        val top = minOf(SCAN_TOP, worldInfo.maxHeight - 1)
        for (x in sx until sx + 16) for (z in sz until sz + 16) for (y in minY..top) {
            if (region.getType(x, y, z) in SEED) removeGeode(region, x, y, z, minY)
        }
    }

    private fun removeGeode(region: LimitedRegion, x0: Int, y0: Int, z0: Int, minY: Int) {
        // 殻をたどって全ブロックを集める
        val visited = HashSet<Long>()
        val queue = ArrayDeque<IntArray>()
        val shell = ArrayList<IntArray>()
        fun key(x: Int, y: Int, z: Int) = (x.toLong() and 0x3FFFFFF shl 38) or (z.toLong() and 0x3FFFFFF shl 12) or (y.toLong() and 0xFFF)
        queue.add(intArrayOf(x0, y0, z0))
        visited.add(key(x0, y0, z0))
        while (queue.isNotEmpty() && shell.size < MAX_BLOCKS) {
            val p = queue.removeFirst()
            shell.add(p)
            for (n in NEIGHBORS) {
                val x = p[0] + n[0]
                val y = p[1] + n[1]
                val z = p[2] + n[2]
                if (y < minY || !region.isInRegion(x, y, z) || !visited.add(key(x, y, z))) continue
                if (region.getType(x, y, z) in SHELL) queue.add(intArrayOf(x, y, z))
            }
        }
        if (shell.isEmpty()) return

        // 殻の外接箱 (内側の空洞を埋める範囲)
        var minX = Int.MAX_VALUE; var maxX = Int.MIN_VALUE
        var minYb = Int.MAX_VALUE; var maxYb = Int.MIN_VALUE
        var minZ = Int.MAX_VALUE; var maxZ = Int.MIN_VALUE
        for (p in shell) {
            region.setType(p[0], p[1], p[2], Material.STONE)
            minX = minOf(minX, p[0]); maxX = maxOf(maxX, p[0])
            minYb = minOf(minYb, p[1]); maxYb = maxOf(maxYb, p[1])
            minZ = minOf(minZ, p[2]); maxZ = maxOf(maxZ, p[2])
        }

        // 外接箱に内接する楕円体の中の空気を石で埋める(殻の中の空洞)。洞窟と交差していた場合はその部分も少し埋まる
        val cx = (minX + maxX) / 2.0
        val cy = (minYb + maxYb) / 2.0
        val cz = (minZ + maxZ) / 2.0
        val rx = (maxX - minX) / 2.0 + 0.5
        val ry = (maxYb - minYb) / 2.0 + 0.5
        val rz = (maxZ - minZ) / 2.0 + 0.5
        for (x in minX..maxX) for (y in minYb..maxYb) for (z in minZ..maxZ) {
            val dx = (x - cx) / rx
            val dy = (y - cy) / ry
            val dz = (z - cz) / rz
            if (dx * dx + dy * dy + dz * dz > 1.0 || !region.isInRegion(x, y, z)) continue
            if (region.getType(x, y, z).isAir) region.setType(x, y, z, Material.STONE)
        }
    }
}

/** そのワールドが洞窟除去ワールド (地形設定 legacyworld:trimmed) かどうか */
object TrimmedWorlds {
    fun isTrimmed(world: World): Boolean {
        if (world.environment != World.Environment.NORMAL) return false
        // 地形設定の ID は API に無いので、サーバー内部の生成器から読む(失敗したら Y<0 が無いことで判定)
        return runCatching {
            val handle = world.javaClass.getMethod("getHandle").invoke(world)
            val source = handle.javaClass.getMethod("getChunkSource").invoke(handle)
            val generator = source.javaClass.getMethod("getGenerator").invoke(source)
            val settings = generator.javaClass.methods.first { it.name == "generatorSettings" && it.parameterCount == 0 }.invoke(generator)
            settings.toString().contains("${CaveTrimPack.NAMESPACE}:trimmed")
        }.getOrElse { world.minHeight >= 0 }
    }
}
