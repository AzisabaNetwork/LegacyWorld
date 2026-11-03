package net.azisaba.legacyworld.gen

import net.azisaba.legacyworld.biome.Category
import net.azisaba.legacyworld.biome.LegacyBiome
import net.azisaba.legacyworld.biome.LegacyBiomeSource
import net.azisaba.legacyworld.noise.MH
import net.azisaba.legacyworld.noise.OctavesNoise
import net.azisaba.legacyworld.noise.PerlinNoise
import net.azisaba.legacyworld.noise.SharedSeedRandom
import java.util.BitSet

/**
 * 1.15.2 OverworldChunkGenerator (NoiseChunkGenerator) の移植。
 * Y=0..255 / 海面 63 / 水平4・垂直8 のノイズ格子。
 */
class LegacyTerrain(val seed: Long, val carversEnabled: Boolean = true) {
    val biomes = LegacyBiomeSource(seed)
    private val minLimit: OctavesNoise
    private val maxLimit: OctavesNoise
    private val mainNoise: OctavesNoise
    private val surfaceNoise: PerlinNoise
    private val depthNoise: OctavesNoise
    private val surfaces = SurfaceBuilders(seed)

    private val landCarvers = listOf(CaveCarver(0.14285715f), CanyonCarver(0.02f))
    private val oceanAirCarvers = listOf(CaveCarver(0.06666667f), CanyonCarver(0.02f))
    private val oceanLiquidCarvers = listOf(UnderwaterCanyonCarver(0.02f), UnderwaterCaveCarver(0.06666667f))

    init {
        val r = SharedSeedRandom(seed)
        minLimit = OctavesNoise(r, 16)
        maxLimit = OctavesNoise(r, 16)
        mainNoise = OctavesNoise(r, 8)
        surfaceNoise = PerlinNoise(r, 4)
        r.skip(2620)
        depthNoise = OctavesNoise(r, 16)
    }

    /* ---------------- ノイズ ---------------- */

    private fun sampleNoise(x: Int, y: Int, z: Int): Double {
        val xzScale = 684.4119873046875 // (double) 684.412F
        val yScale = 684.4119873046875
        val xzMain = 8.555149841308594
        val yMain = 4.277574920654297
        var d0 = 0.0
        var d1 = 0.0
        var d2 = 0.0
        var d3 = 1.0
        for (i in 0 until 16) {
            val d4 = OctavesNoise.maintainPrecision(x.toDouble() * xzScale * d3)
            val d5 = OctavesNoise.maintainPrecision(y.toDouble() * yScale * d3)
            val d6 = OctavesNoise.maintainPrecision(z.toDouble() * xzScale * d3)
            val d7 = yScale * d3
            d0 += minLimit.octave(i).sample(d4, d5, d6, d7, y.toDouble() * d7) / d3
            d1 += maxLimit.octave(i).sample(d4, d5, d6, d7, y.toDouble() * d7) / d3
            if (i < 8) {
                d2 += mainNoise.octave(i).sample(
                    OctavesNoise.maintainPrecision(x.toDouble() * xzMain * d3),
                    OctavesNoise.maintainPrecision(y.toDouble() * yMain * d3),
                    OctavesNoise.maintainPrecision(z.toDouble() * xzMain * d3),
                    yMain * d3, y.toDouble() * yMain * d3,
                ) / d3
            }
            d3 /= 2.0
        }
        return MH.clampedLerp(d0 / 512.0, d1 / 512.0, (d2 / 10.0 + 1.0) / 2.0)
    }

    private fun noiseDepth(nx: Int, nz: Int): Double {
        var d0 = depthNoise.getValue((nx * 200).toDouble(), 10.0, (nz * 200).toDouble(), 1.0, 0.0, true) / 8000.0
        if (d0 < 0.0) d0 = -d0 * 0.3
        d0 = d0 * 3.0 - 2.0
        if (d0 < 0.0) {
            d0 /= 28.0
        } else {
            if (d0 > 1.0) d0 = 1.0
            d0 /= 40.0
        }
        return d0
    }

    /** getBiomeNoiseColumn: [depth, scale] */
    private fun biomeColumn(nx: Int, nz: Int, biomeAt: (Int, Int) -> Int): DoubleArray {
        var f = 0.0f
        var f1 = 0.0f
        var f2 = 0.0f
        val f3 = LegacyBiome.of(biomeAt(nx, nz)).depth
        for (k in -2..2) for (l in -2..2) {
            val biome = LegacyBiome.of(biomeAt(nx + k, nz + l))
            val f4 = biome.depth
            val f5 = biome.scale
            var f6 = WEIGHTS[k + 2 + (l + 2) * 5] / (f4 + 2.0f)
            if (biome.depth > f3) f6 /= 2.0f
            f += f5 * f6
            f1 += f4 * f6
            f2 += f6
        }
        f /= f2
        f1 /= f2
        f = f * 0.9f + 0.1f
        f1 = (f1 * 4.0f - 1.0f) / 8.0f
        return doubleArrayOf(f1.toDouble() + noiseDepth(nx, nz), f.toDouble())
    }

    private fun fillColumn(col: DoubleArray, nx: Int, nz: Int, biomeAt: (Int, Int) -> Int) {
        val bc = biomeColumn(nx, nz, biomeAt)
        val depth = bc[0]
        val scale = bc[1]
        val topSlideStart = (NOISE_Y + 1 - 4).toDouble()
        for (i in 0..NOISE_Y) {
            var d4 = sampleNoise(nx, i, nz)
            var d1 = (i.toDouble() - (8.5 + depth * 8.5 / 8.0 * 4.0)) * 12.0 * 128.0 / 256.0 / scale
            if (d1 < 0.0) d1 *= 4.0
            d4 -= d1
            if (i.toDouble() > topSlideStart) d4 = MH.clampedLerp(d4, -10.0, (i.toDouble() - topSlideStart) / 3.0)
            col[i] = d4
        }
    }

    /* ---------------- チャンク生成 ---------------- */

    fun generate(chunkX: Int, chunkZ: Int): ChunkBuffer {
        val c = ChunkBuffer()
        // チャンク周辺の noise biome (quart) をまとめて取得
        val qx0 = chunkX * 4 - 2
        val qz0 = chunkZ * 4 - 2
        val qa = biomes.noiseArea(qx0, qz0, 10, 10)
        val noiseBiome: (Int, Int) -> Int = { qx, qz ->
            val ix = qx - qx0
            val iz = qz - qz0
            if (ix in 0 until 10 && iz in 0 until 10) qa[iz * 10 + ix] else biomes.noiseBiome(qx, qz)
        }
        val blockBiome: (Int, Int) -> LegacyBiome = { x, z -> LegacyBiome.of(biomes.blockBiome(x, z, noiseBiome)) }

        fillNoise(c, chunkX, chunkZ, noiseBiome)
        buildSurface(c, chunkX, chunkZ, blockBiome)
        if (carversEnabled) carve(c, chunkX, chunkZ, blockBiome)
        return c
    }

    private fun fillNoise(c: ChunkBuffer, chunkX: Int, chunkZ: Int, biomeAt: (Int, Int) -> Int) {
        val cols = Array(5) { ix -> Array(5) { iz -> DoubleArray(NOISE_Y + 1).also { fillColumn(it, chunkX * 4 + ix, chunkZ * 4 + iz, biomeAt) } } }
        for (i2 in 0 until 4) for (j5 in 0 until 4) for (k2 in NOISE_Y - 1 downTo 0) {
            val d16 = cols[i2][j5][k2]
            val d17 = cols[i2][j5 + 1][k2]
            val d18 = cols[i2 + 1][j5][k2]
            val d0 = cols[i2 + 1][j5 + 1][k2]
            val d1 = cols[i2][j5][k2 + 1]
            val d2 = cols[i2][j5 + 1][k2 + 1]
            val d3 = cols[i2 + 1][j5][k2 + 1]
            val d4 = cols[i2 + 1][j5 + 1][k2 + 1]
            for (l2 in 7 downTo 0) {
                val y = k2 * 8 + l2
                val d5 = l2 / 8.0
                val d6 = MH.lerp(d5, d16, d1)
                val d7 = MH.lerp(d5, d18, d3)
                val d8 = MH.lerp(d5, d17, d2)
                val d9 = MH.lerp(d5, d0, d4)
                for (l3 in 0 until 4) {
                    val lx = i2 * 4 + l3
                    val d10 = l3 / 4.0
                    val d11 = MH.lerp(d10, d6, d7)
                    val d12 = MH.lerp(d10, d8, d9)
                    for (k4 in 0 until 4) {
                        val lz = j5 * 4 + k4
                        val d14 = MH.lerp(k4 / 4.0, d11, d12)
                        c[lx, y, lz] = when {
                            d14 > 0.0 -> B.STONE
                            y < SEA_LEVEL -> B.WATER
                            else -> B.AIR
                        }
                    }
                }
            }
        }
    }

    private fun buildSurface(c: ChunkBuffer, chunkX: Int, chunkZ: Int, blockBiome: (Int, Int) -> LegacyBiome) {
        val rand = SharedSeedRandom()
        rand.setBaseChunkSeed(chunkX, chunkZ)
        val sx = chunkX * 16
        val sz = chunkZ * 16
        for (i1 in 0 until 16) for (j1 in 0 until 16) {
            val x = sx + i1
            val z = sz + j1
            val start = c.topY(i1, j1) + 1
            val noise = surfaceNoise.noiseAt(x * 0.0625, z * 0.0625)
            surfaces.build(blockBiome(x, z), rand, c, x, z, start, noise, SEA_LEVEL)
        }
        // makeBedrock: x が最内ループ (BlockPos.getAllInBoxMutable の順序)
        for (lz in 0 until 16) for (lx in 0 until 16) {
            for (y in 4 downTo 0) if (y <= rand.nextInt(5)) c[lx, y, lz] = B.BEDROCK
        }
    }

    private fun carve(c: ChunkBuffer, chunkX: Int, chunkZ: Int, blockBiome: (Int, Int) -> LegacyBiome) {
        val biome = blockBiome(chunkX * 16, chunkZ * 16)
        val ocean = biome.category == Category.OCEAN
        val stages = if (ocean) listOf(oceanAirCarvers, oceanLiquidCarvers) else listOf(landCarvers)
        val rand = SharedSeedRandom()
        for (carvers in stages) {
            val ctx = CarveContext(c, chunkX, chunkZ, SEA_LEVEL, BitSet(65536), blockBiome)
            for (l in chunkX - 8..chunkX + 8) for (i1 in chunkZ - 8..chunkZ + 8) {
                for ((j1, carver) in carvers.withIndex()) {
                    rand.setLargeFeatureSeed(seed + j1, l, i1)
                    if (carver.shouldCarve(rand)) carver.carve(ctx, rand, l, i1)
                }
            }
        }
    }

    /**
     * 指定位置の地形高さ(最上部固体ブロック y + 1)。構造物配置などの getBaseHeight 用。
     * 地表処理前の石/水の密度だけで判定する。
     */
    fun baseHeight(x: Int, z: Int, includeWater: Boolean): Int {
        val nx = x shr 2
        val nz = z shr 2
        val biomeAt: (Int, Int) -> Int = { qx, qz -> biomes.noiseBiome(qx, qz) }
        val c00 = DoubleArray(NOISE_Y + 1).also { fillColumn(it, nx, nz, biomeAt) }
        val c01 = DoubleArray(NOISE_Y + 1).also { fillColumn(it, nx, nz + 1, biomeAt) }
        val c10 = DoubleArray(NOISE_Y + 1).also { fillColumn(it, nx + 1, nz, biomeAt) }
        val c11 = DoubleArray(NOISE_Y + 1).also { fillColumn(it, nx + 1, nz + 1, biomeAt) }
        val fx = (x and 3) / 4.0
        val fz = (z and 3) / 4.0
        for (k2 in NOISE_Y - 1 downTo 0) for (l2 in 7 downTo 0) {
            val d5 = l2 / 8.0
            val d6 = MH.lerp(d5, c00[k2], c00[k2 + 1])
            val d7 = MH.lerp(d5, c10[k2], c10[k2 + 1])
            val d8 = MH.lerp(d5, c01[k2], c01[k2 + 1])
            val d9 = MH.lerp(d5, c11[k2], c11[k2 + 1])
            val d = MH.lerp(fz, MH.lerp(fx, d6, d7), MH.lerp(fx, d8, d9))
            val y = k2 * 8 + l2
            if (d > 0.0) return if (includeWater) maxOf(y + 1, SEA_LEVEL) else y + 1
        }
        return if (includeWater) SEA_LEVEL else 0
    }

    companion object {
        const val SEA_LEVEL = 63
        const val NOISE_Y = 32

        private val WEIGHTS = FloatArray(25).also { p ->
            for (i in -2..2) for (j in -2..2) {
                p[i + 2 + (j + 2) * 5] = 10.0f / MH.sqrtF((i * i + j * j).toFloat() + 0.2f)
            }
        }
    }
}
