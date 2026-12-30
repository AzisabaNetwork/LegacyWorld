package net.azisaba.legacyworld.gen

import org.bukkit.Material

/** 生成中に使う軽量ブロック ID (Material への変換表付き) */
object B {
    const val AIR = 0
    const val STONE = 1
    const val WATER = 2
    const val LAVA = 3
    const val BEDROCK = 4
    const val GRASS_BLOCK = 5
    const val DIRT = 6
    const val GRAVEL = 7
    const val SAND = 8
    const val RED_SAND = 9
    const val SANDSTONE = 10
    const val RED_SANDSTONE = 11
    const val COARSE_DIRT = 12
    const val PODZOL = 13
    const val MYCELIUM = 14
    const val SNOW_BLOCK = 15
    const val ICE = 16
    const val PACKED_ICE = 17
    const val CAVE_AIR = 18
    const val MAGMA_BLOCK = 19
    const val OBSIDIAN = 20
    const val TERRACOTTA = 21
    const val WHITE_TERRACOTTA = 22
    const val ORANGE_TERRACOTTA = 23
    const val YELLOW_TERRACOTTA = 24
    const val BROWN_TERRACOTTA = 25
    const val RED_TERRACOTTA = 26
    const val LIGHT_GRAY_TERRACOTTA = 27
    const val NETHERRACK = 28
    const val SOUL_SAND = 29

    val MATERIALS: Array<Material> = arrayOf(
        Material.AIR, Material.STONE, Material.WATER, Material.LAVA, Material.BEDROCK,
        Material.GRASS_BLOCK, Material.DIRT, Material.GRAVEL, Material.SAND, Material.RED_SAND,
        Material.SANDSTONE, Material.RED_SANDSTONE, Material.COARSE_DIRT, Material.PODZOL, Material.MYCELIUM,
        Material.SNOW_BLOCK, Material.ICE, Material.PACKED_ICE, Material.CAVE_AIR, Material.MAGMA_BLOCK,
        Material.OBSIDIAN, Material.TERRACOTTA, Material.WHITE_TERRACOTTA, Material.ORANGE_TERRACOTTA,
        Material.YELLOW_TERRACOTTA, Material.BROWN_TERRACOTTA, Material.RED_TERRACOTTA, Material.LIGHT_GRAY_TERRACOTTA,
        Material.NETHERRACK, Material.SOUL_SAND,
    )

    fun isAir(b: Int) = b == AIR || b == CAVE_AIR
    fun isTerracotta(b: Int) = b in TERRACOTTA..LIGHT_GRAY_TERRACOTTA && b != TERRACOTTA
}

/** 16x256x16 の生成用バッファ */
class ChunkBuffer {
    val blocks = ByteArray(16 * 16 * HEIGHT)

    operator fun get(x: Int, y: Int, z: Int): Int = blocks[idx(x, y, z)].toInt()
    operator fun set(x: Int, y: Int, z: Int, b: Int) {
        blocks[idx(x, y, z)] = b.toByte()
    }

    /** WORLD_SURFACE_WG 相当: 最上部の非空気ブロックの y (無ければ -1) */
    fun topY(x: Int, z: Int): Int {
        val base = (x * 16 + z) * HEIGHT
        for (y in HEIGHT - 1 downTo 0) if (blocks[base + y].toInt() != B.AIR) return y
        return -1
    }

    companion object {
        const val HEIGHT = 256
        fun idx(x: Int, y: Int, z: Int) = (x * 16 + z) * HEIGHT + y
    }
}
