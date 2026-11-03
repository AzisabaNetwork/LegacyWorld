package net.azisaba.legacyworld.gen

import net.azisaba.legacyworld.biome.Configs
import net.azisaba.legacyworld.biome.LegacyBiome
import net.azisaba.legacyworld.biome.SurfaceConfig
import net.azisaba.legacyworld.biome.SurfaceType
import net.azisaba.legacyworld.noise.PerlinNoise
import net.azisaba.legacyworld.noise.SharedSeedRandom
import java.util.Random
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToLong

/** 1.15.2 の Biome.getTemperature 系 (地表生成で使う分) */
object Climate {
    private val TEMPERATURE_NOISE = PerlinNoise(SharedSeedRandom(1234L), 1)
    val INFO_NOISE = PerlinNoise(SharedSeedRandom(2345L), 1)
    private val FROZEN_NOISE = PerlinNoise(SharedSeedRandom(3456L), 3)

    fun temperature(biome: LegacyBiome, x: Int, y: Int, z: Int): Float {
        var f = biome.temperature
        if (biome == LegacyBiome.FROZEN_OCEAN || biome == LegacyBiome.DEEP_FROZEN_OCEAN) {
            val d0 = FROZEN_NOISE.getValue(x * 0.05, z * 0.05, false)
            val d1 = INFO_NOISE.getValue(x * 0.2, z * 0.2, false)
            if (d0 + d1 < 0.3) {
                val d3 = INFO_NOISE.getValue(x * 0.09, z * 0.09, false)
                if (d3 < 0.8) f = 0.2f
            }
        }
        return if (y > 64) {
            val t = (TEMPERATURE_NOISE.getValue((x.toFloat() / 8.0f).toDouble(), (z.toFloat() / 8.0f).toDouble(), false) * 4.0).toFloat()
            f - (t + y.toFloat() - 64.0f) * 0.05f / 30.0f
        } else f
    }
}

/**
 * 1.15.2 の SurfaceBuilder 群。状態(バッドランドの縞模様等)はワールドシードで一度だけ初期化する。
 */
class SurfaceBuilders(seed: Long) {
    // BadlandsSurfaceBuilder.func_215430_b
    private val bands = IntArray(64) { B.TERRACOTTA }
    private val bandNoise: PerlinNoise
    // 浸食されたバッドランド用
    private val erodedPillarNoise: PerlinNoise
    private val erodedPillarRoofNoise: PerlinNoise
    // 凍った海の氷山
    private val icebergNoise: PerlinNoise
    private val icebergRoofNoise: PerlinNoise

    init {
        val r = SharedSeedRandom(seed)
        bandNoise = PerlinNoise(r, 1)
        var l1 = 0
        while (l1 < 64) {
            l1 += r.nextInt(5) + 1
            if (l1 < 64) bands[l1] = B.ORANGE_TERRACOTTA
            l1++
        }
        fun stripes(block: Int, extra: Int) {
            val n = r.nextInt(4) + 2
            for (i in 0 until n) {
                val len = r.nextInt(3) + extra
                val start = r.nextInt(64)
                var l = 0
                while (start + l < 64 && l < len) { bands[start + l] = block; l++ }
            }
        }
        stripes(B.YELLOW_TERRACOTTA, 1)
        stripes(B.BROWN_TERRACOTTA, 2)
        stripes(B.RED_TERRACOTTA, 1)
        val k3 = r.nextInt(3) + 3
        var j4 = 0
        for (l4 in 0 until k3) {
            j4 += r.nextInt(16) + 4
            var k1 = 0
            while (j4 + k1 < 64 && k1 < 1) {
                bands[j4 + k1] = B.WHITE_TERRACOTTA
                if (j4 + k1 > 1 && r.nextBoolean()) bands[j4 + k1 - 1] = B.LIGHT_GRAY_TERRACOTTA
                if (j4 + k1 < 63 && r.nextBoolean()) bands[j4 + k1 + 1] = B.LIGHT_GRAY_TERRACOTTA
                k1++
            }
        }
        val r2 = SharedSeedRandom(seed)
        erodedPillarNoise = PerlinNoise(r2, 4)
        erodedPillarRoofNoise = PerlinNoise(r2, 1)
        val r3 = SharedSeedRandom(seed)
        icebergNoise = PerlinNoise(r3, 4)
        icebergRoofNoise = PerlinNoise(r3, 1)
    }

    fun build(biome: LegacyBiome, rand: Random, c: ChunkBuffer, x: Int, z: Int, start: Int, noise: Double, sea: Int) {
        when (biome.surface) {
            SurfaceType.DEFAULT -> default(rand, c, biome, x, z, start, noise, sea, biome.config)
            SurfaceType.MOUNTAIN ->
                default(rand, c, biome, x, z, start, noise, sea, if (noise > 1.0) Configs.STONE else Configs.GRASS)
            SurfaceType.SHATTERED_SAVANNA -> default(
                rand, c, biome, x, z, start, noise, sea,
                if (noise > 1.75) Configs.STONE else if (noise > -0.5) Configs.COARSE else Configs.GRASS,
            )
            SurfaceType.GRAVELLY_MOUNTAIN -> default(
                rand, c, biome, x, z, start, noise, sea,
                if (noise < -1.0 || noise > 2.0) Configs.GRAVEL else if (noise > 1.0) Configs.STONE else Configs.GRASS,
            )
            SurfaceType.GIANT_TREE_TAIGA -> default(
                rand, c, biome, x, z, start, noise, sea,
                if (noise > 1.75) Configs.COARSE else if (noise > -0.95) Configs.PODZOL else Configs.GRASS,
            )
            SurfaceType.SWAMP -> {
                val d0 = Climate.INFO_NOISE.getValue(x * 0.25, z * 0.25, false)
                if (d0 > 0.0) {
                    val lx = x and 15
                    val lz = z and 15
                    for (k in start downTo 0) {
                        val b = c[lx, k, lz]
                        if (!B.isAir(b)) {
                            if (k == 62 && b != B.WATER) c[lx, k, lz] = B.WATER
                            break
                        }
                    }
                }
                default(rand, c, biome, x, z, start, noise, sea, biome.config)
            }
            SurfaceType.BADLANDS -> badlands(rand, c, biome, x, z, start, noise, sea, wooded = false)
            SurfaceType.WOODED_BADLANDS -> badlands(rand, c, biome, x, z, start, noise, sea, wooded = true)
            SurfaceType.ERODED_BADLANDS -> eroded(rand, c, biome, x, z, start, noise, sea)
            SurfaceType.FROZEN_OCEAN -> frozenOcean(rand, c, biome, x, z, start, noise, sea)
        }
    }

    /** DefaultSurfaceBuilder */
    private fun default(
        rand: Random, c: ChunkBuffer, biome: LegacyBiome, x: Int, z: Int, start: Int, noise: Double, sea: Int, cfg: SurfaceConfig,
    ) {
        var top = cfg.top
        var under = cfg.under
        var i = -1
        val j = (noise / 3.0 + 3.0 + rand.nextDouble() * 0.25).toInt()
        val lx = x and 15
        val lz = z and 15
        for (y in start downTo 0) {
            val b = c[lx, y, lz]
            if (B.isAir(b)) {
                i = -1
            } else if (b == B.STONE) {
                if (i == -1) {
                    if (j <= 0) {
                        top = B.AIR
                        under = B.STONE
                    } else if (y >= sea - 4 && y <= sea + 1) {
                        top = cfg.top
                        under = cfg.under
                    }
                    if (y < sea && B.isAir(top)) {
                        top = if (Climate.temperature(biome, x, y, z) < 0.15f) B.ICE else B.WATER
                    }
                    i = j
                    if (y >= sea - 1) {
                        c[lx, y, lz] = top
                    } else if (y < sea - 7 - j) {
                        top = B.AIR
                        under = B.STONE
                        c[lx, y, lz] = cfg.underwater
                    } else {
                        c[lx, y, lz] = under
                    }
                } else if (i > 0) {
                    i--
                    c[lx, y, lz] = under
                    if (i == 0 && under == B.SAND && j > 1) {
                        i = rand.nextInt(4) + max(0, y - 63)
                        under = B.SANDSTONE
                    }
                }
            }
        }
    }

    private fun band(x: Int, y: Int, z: Int): Int {
        val i = (bandNoise.getValue(x / 512.0, z / 512.0, false) * 2.0).roundToLong().toInt()
        return bands[(y + i + 64) % 64]
    }

    /** BadlandsSurfaceBuilder / WoodedBadlandsSurfaceBuilder */
    private fun badlands(
        rand: Random, c: ChunkBuffer, biome: LegacyBiome, x: Int, z: Int, start: Int, noise: Double, sea: Int, wooded: Boolean,
    ) {
        val lx = x and 15
        val lz = z and 15
        var top = B.WHITE_TERRACOTTA
        var under = biome.config.under
        val k = (noise / 3.0 + 3.0 + rand.nextDouble() * 0.25).toInt()
        val flag = cos(noise / 3.0 * Math.PI) > 0.0
        var l = -1
        var flag1 = false
        var i1 = 0
        for (y in start downTo 0) {
            if (i1 >= 15) continue
            val b = c[lx, y, lz]
            if (B.isAir(b)) {
                l = -1
            } else if (b == B.STONE) {
                if (l == -1) {
                    flag1 = false
                    if (k <= 0) {
                        top = B.AIR
                        under = B.STONE
                    } else if (y >= sea - 4 && y <= sea + 1) {
                        top = B.WHITE_TERRACOTTA
                        under = biome.config.under
                    }
                    if (y < sea && B.isAir(top)) top = B.WATER
                    l = k + max(0, y - sea)
                    if (y >= sea - 1) {
                        if (wooded && y > 86 + k * 2) {
                            c[lx, y, lz] = if (flag) B.COARSE_DIRT else B.GRASS_BLOCK
                        } else if (y > sea + 3 + k) {
                            c[lx, y, lz] = if (y in 64..127) (if (flag) B.TERRACOTTA else band(x, y, z)) else B.ORANGE_TERRACOTTA
                        } else {
                            c[lx, y, lz] = biome.config.top
                            flag1 = true
                        }
                    } else {
                        c[lx, y, lz] = under
                        if (if (wooded) under == B.WHITE_TERRACOTTA else B.isTerracotta(under)) c[lx, y, lz] = B.ORANGE_TERRACOTTA
                    }
                } else if (l > 0) {
                    l--
                    c[lx, y, lz] = if (flag1) B.ORANGE_TERRACOTTA else band(x, y, z)
                }
                i1++
            }
        }
    }

    /** ErodedBadlandsSurfaceBuilder (テラコッタの柱) */
    private fun eroded(rand: Random, c: ChunkBuffer, biome: LegacyBiome, x: Int, z: Int, start: Int, noise: Double, sea: Int) {
        var d0 = 0.0
        val d1 = min(abs(noise), erodedPillarNoise.getValue(x * 0.25, z * 0.25, false))
        if (d1 > 0.0) {
            val d3 = abs(erodedPillarRoofNoise.getValue(x * 0.001953125, z * 0.001953125, false))
            d0 = d1 * d1 * 2.5
            val d4 = ceil(d3 * 50.0) + 14.0
            if (d0 > d4) d0 = d4
            d0 += 64.0
        }
        val lx = x and 15
        val lz = z and 15
        var top = B.WHITE_TERRACOTTA
        var under = biome.config.under
        val k = (noise / 3.0 + 3.0 + rand.nextDouble() * 0.25).toInt()
        val flag = cos(noise / 3.0 * Math.PI) > 0.0
        var j = -1
        var flag1 = false
        for (y in max(start, d0.toInt() + 1) downTo 0) {
            if (B.isAir(c[lx, y, lz]) && y < d0.toInt()) c[lx, y, lz] = B.STONE
            val b = c[lx, y, lz]
            if (B.isAir(b)) {
                j = -1
            } else if (b == B.STONE) {
                if (j == -1) {
                    flag1 = false
                    if (k <= 0) {
                        top = B.AIR
                        under = B.STONE
                    } else if (y >= sea - 4 && y <= sea + 1) {
                        top = B.WHITE_TERRACOTTA
                        under = biome.config.under
                    }
                    if (y < sea && B.isAir(top)) top = B.WATER
                    j = k + max(0, y - sea)
                    if (y >= sea - 1) {
                        if (y <= sea + 3 + k) {
                            c[lx, y, lz] = biome.config.top
                            flag1 = true
                        } else {
                            c[lx, y, lz] = if (y in 64..127) (if (flag) B.TERRACOTTA else band(x, y, z)) else B.ORANGE_TERRACOTTA
                        }
                    } else {
                        c[lx, y, lz] = under
                        if (B.isTerracotta(under)) c[lx, y, lz] = B.ORANGE_TERRACOTTA
                    }
                } else if (j > 0) {
                    j--
                    c[lx, y, lz] = if (flag1) B.ORANGE_TERRACOTTA else band(x, y, z)
                }
            }
        }
    }

    /** FrozenOceanSurfaceBuilder (氷山) */
    private fun frozenOcean(rand: Random, c: ChunkBuffer, biome: LegacyBiome, x: Int, z: Int, start: Int, noise: Double, sea: Int) {
        var d0 = 0.0
        var d1 = 0.0
        val f = Climate.temperature(biome, x, 63, z)
        val d2 = min(abs(noise), icebergNoise.getValue(x * 0.1, z * 0.1, false))
        if (d2 > 1.8) {
            val d4 = abs(icebergRoofNoise.getValue(x * 0.09765625, z * 0.09765625, false))
            d0 = d2 * d2 * 1.2
            val d5 = ceil(d4 * 40.0) + 14.0
            if (d0 > d5) d0 = d5
            if (f > 0.1f) d0 -= 2.0
            if (d0 > 2.0) {
                d1 = sea.toDouble() - d0 - 7.0
                d0 += sea.toDouble()
            } else {
                d0 = 0.0
            }
        }
        val lx = x and 15
        val lz = z and 15
        var under = biome.config.under
        var top = biome.config.top
        val i2 = (noise / 3.0 + 3.0 + rand.nextDouble() * 0.25).toInt()
        var j = -1
        var k = 0
        val l = 2 + rand.nextInt(4)
        val i1 = sea + 18 + rand.nextInt(10)
        for (y in max(start, d0.toInt() + 1) downTo 0) {
            val cur = c[lx, y, lz]
            if (B.isAir(cur) && y < d0.toInt() && rand.nextDouble() > 0.01) {
                c[lx, y, lz] = B.PACKED_ICE
            } else if (cur == B.WATER && y > d1.toInt() && y < sea && d1 != 0.0 && rand.nextDouble() > 0.15) {
                c[lx, y, lz] = B.PACKED_ICE
            }
            val b = c[lx, y, lz]
            if (B.isAir(b)) {
                j = -1
            } else if (b != B.STONE) {
                if (b == B.PACKED_ICE && k <= l && y > i1) {
                    c[lx, y, lz] = B.SNOW_BLOCK
                    k++
                }
            } else if (j == -1) {
                if (i2 <= 0) {
                    top = B.AIR
                    under = B.STONE
                } else if (y >= sea - 4 && y <= sea + 1) {
                    top = biome.config.top
                    under = biome.config.under
                }
                if (y < sea && B.isAir(top)) {
                    top = if (Climate.temperature(biome, x, y, z) < 0.15f) B.ICE else B.WATER
                }
                j = i2
                if (y >= sea - 1) {
                    c[lx, y, lz] = top
                } else if (y < sea - 7 - i2) {
                    top = B.AIR
                    under = B.STONE
                    c[lx, y, lz] = B.GRAVEL
                } else {
                    c[lx, y, lz] = under
                }
            } else if (j > 0) {
                j--
                c[lx, y, lz] = under
                if (j == 0 && under == B.SAND && i2 > 1) {
                    j = rand.nextInt(4) + max(0, y - 63)
                    under = B.SANDSTONE
                }
            }
        }
    }
}
