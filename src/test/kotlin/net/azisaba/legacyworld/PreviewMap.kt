package net.azisaba.legacyworld

import net.azisaba.legacyworld.biome.LegacyBiome
import net.azisaba.legacyworld.gen.B
import net.azisaba.legacyworld.gen.LegacyTerrain
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO

/**
 * サーバー無しで生成結果を確認するためのプレビュー。
 * 使い方: gradle previewMap -Pseed=12345 -Pradius=16 -Pout=preview.png
 * 地表ブロック色 + 高さの陰影で描画し、別画像にバイオーム(1:4)と Y=11..40 の洞窟断面を出す。
 */
fun main(args: Array<String>) {
    val seed = args.getOrNull(0)?.toLong() ?: 0L
    val radius = args.getOrNull(1)?.toInt() ?: 16
    val out = File(args.getOrNull(2) ?: "preview.png")
    val terrain = LegacyTerrain(seed)
    val size = radius * 2 * 16
    val surface = BufferedImage(size, size, BufferedImage.TYPE_INT_RGB)
    val caves = BufferedImage(size, size, BufferedImage.TYPE_INT_RGB)
    val biomes = BufferedImage(size, size, BufferedImage.TYPE_INT_RGB)
    val t0 = System.nanoTime()
    for (cx in -radius until radius) for (cz in -radius until radius) {
        val c = terrain.generate(cx, cz)
        for (x in 0 until 16) for (z in 0 until 16) {
            val px = (cx + radius) * 16 + x
            val pz = (cz + radius) * 16 + z
            val y = c.topY(x, z)
            val b = c[x, y, z]
            val shade = 0.55 + (y.coerceIn(0, 160) / 160.0) * 0.6
            surface.setRGB(px, pz, scale(blockColor(b), if (b == B.WATER) 1.0 else shade))
            var air = 0
            for (yy in 11..40) if (B.isAir(c[x, yy, z]) || c[x, yy, z] == B.WATER) air++
            val lava = c[x, 10, z] == B.LAVA
            caves.setRGB(px, pz, if (lava) 0xd04010 else if (air > 0) 0x202020 + (air * 6 shl 16) + (air * 6 shl 8) + air * 6 else 0x101010)
            val bx = cx * 16 + x
            val bz = cz * 16 + z
            biomes.setRGB(px, pz, biomeColor(LegacyBiome.of(terrain.biomes.noiseBiome(bx shr 2, bz shr 2))))
        }
    }
    println("generated ${radius * 2 * radius * 2} chunks in ${(System.nanoTime() - t0) / 1_000_000} ms")
    ImageIO.write(surface, "png", out)
    ImageIO.write(caves, "png", File(out.parentFile, out.nameWithoutExtension + "-caves.png"))
    ImageIO.write(biomes, "png", File(out.parentFile, out.nameWithoutExtension + "-biomes.png"))
}

private fun scale(rgb: Int, f: Double): Int {
    val r = ((rgb shr 16 and 255) * f).toInt().coerceIn(0, 255)
    val g = ((rgb shr 8 and 255) * f).toInt().coerceIn(0, 255)
    val b = ((rgb and 255) * f).toInt().coerceIn(0, 255)
    return (r shl 16) or (g shl 8) or b
}

private fun blockColor(b: Int) = when (b) {
    B.GRASS_BLOCK -> 0x5fa040
    B.WATER -> 0x3050c0
    B.SAND, B.SANDSTONE -> 0xdccf9a
    B.RED_SAND -> 0xbf6a2a
    B.STONE -> 0x808080
    B.GRAVEL -> 0x8a7f7a
    B.DIRT, B.COARSE_DIRT -> 0x86603c
    B.PODZOL -> 0x5c3f18
    B.MYCELIUM -> 0x8a6f8a
    B.SNOW_BLOCK -> 0xf0f0f0
    B.ICE, B.PACKED_ICE -> 0x9ec0f5
    B.TERRACOTTA, B.ORANGE_TERRACOTTA -> 0xa05530
    B.WHITE_TERRACOTTA, B.LIGHT_GRAY_TERRACOTTA -> 0xd0b0a0
    B.YELLOW_TERRACOTTA -> 0xb88530
    B.BROWN_TERRACOTTA -> 0x4d3324
    B.RED_TERRACOTTA -> 0x8f3d2e
    else -> 0xff00ff
}

private fun biomeColor(b: LegacyBiome): Int = when (b) {
    LegacyBiome.OCEAN -> 0x000070
    LegacyBiome.DEEP_OCEAN -> 0x000030
    LegacyBiome.WARM_OCEAN -> 0x0000ac
    LegacyBiome.LUKEWARM_OCEAN, LegacyBiome.DEEP_LUKEWARM_OCEAN -> 0x000090
    LegacyBiome.COLD_OCEAN, LegacyBiome.DEEP_COLD_OCEAN -> 0x202070
    LegacyBiome.FROZEN_OCEAN, LegacyBiome.DEEP_FROZEN_OCEAN -> 0x7070d6
    LegacyBiome.PLAINS, LegacyBiome.SUNFLOWER_PLAINS -> 0x8db360
    LegacyBiome.DESERT, LegacyBiome.DESERT_HILLS, LegacyBiome.DESERT_LAKES -> 0xfa9418
    LegacyBiome.MOUNTAINS, LegacyBiome.MOUNTAIN_EDGE, LegacyBiome.GRAVELLY_MOUNTAINS -> 0x606060
    LegacyBiome.WOODED_MOUNTAINS, LegacyBiome.MODIFIED_GRAVELLY_MOUNTAINS -> 0x507050
    LegacyBiome.FOREST, LegacyBiome.WOODED_HILLS, LegacyBiome.FLOWER_FOREST -> 0x056621
    LegacyBiome.TAIGA, LegacyBiome.TAIGA_HILLS, LegacyBiome.TAIGA_MOUNTAINS -> 0x0b6659
    LegacyBiome.SWAMP, LegacyBiome.SWAMP_HILLS -> 0x07f9b2
    LegacyBiome.RIVER -> 0x0000ff
    LegacyBiome.FROZEN_RIVER -> 0xa0a0ff
    LegacyBiome.SNOWY_TUNDRA, LegacyBiome.SNOWY_MOUNTAINS, LegacyBiome.ICE_SPIKES -> 0xffffff
    LegacyBiome.MUSHROOM_FIELDS, LegacyBiome.MUSHROOM_FIELD_SHORE -> 0xff00ff
    LegacyBiome.BEACH -> 0xfade55
    LegacyBiome.SNOWY_BEACH -> 0xfaf0c0
    LegacyBiome.STONE_SHORE -> 0xa2a284
    LegacyBiome.JUNGLE, LegacyBiome.JUNGLE_HILLS, LegacyBiome.MODIFIED_JUNGLE -> 0x537b09
    LegacyBiome.JUNGLE_EDGE, LegacyBiome.MODIFIED_JUNGLE_EDGE -> 0x628b17
    LegacyBiome.BAMBOO_JUNGLE, LegacyBiome.BAMBOO_JUNGLE_HILLS -> 0x768e14
    LegacyBiome.BIRCH_FOREST, LegacyBiome.BIRCH_FOREST_HILLS, LegacyBiome.TALL_BIRCH_FOREST, LegacyBiome.TALL_BIRCH_HILLS -> 0x307444
    LegacyBiome.DARK_FOREST, LegacyBiome.DARK_FOREST_HILLS -> 0x40511a
    LegacyBiome.SNOWY_TAIGA, LegacyBiome.SNOWY_TAIGA_HILLS, LegacyBiome.SNOWY_TAIGA_MOUNTAINS -> 0x31554a
    LegacyBiome.GIANT_TREE_TAIGA, LegacyBiome.GIANT_TREE_TAIGA_HILLS, LegacyBiome.GIANT_SPRUCE_TAIGA, LegacyBiome.GIANT_SPRUCE_TAIGA_HILLS -> 0x596651
    LegacyBiome.SAVANNA, LegacyBiome.SHATTERED_SAVANNA -> 0xbdb25f
    LegacyBiome.SAVANNA_PLATEAU, LegacyBiome.SHATTERED_SAVANNA_PLATEAU -> 0xa79d64
    LegacyBiome.BADLANDS, LegacyBiome.ERODED_BADLANDS -> 0xd94515
    else -> 0xb09765
}
