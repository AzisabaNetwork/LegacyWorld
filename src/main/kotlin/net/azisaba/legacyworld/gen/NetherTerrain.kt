package net.azisaba.legacyworld.gen

import net.azisaba.legacyworld.noise.MH
import net.azisaba.legacyworld.noise.OctavesNoise
import net.azisaba.legacyworld.noise.SharedSeedRandom
import net.azisaba.legacyworld.trim.LegacyNetherPack
import java.util.BitSet
import java.util.Random

/**
 * 1.15.2 NetherLevelSource の移植。Y=0..127 / 溶岩の海面 32 / 水平4・垂直8 のノイズ格子。
 * バイオームは 1 種類なので高さの補間にバイオームは関わらない。
 */
class NetherTerrain(private val seed: Long, private val carversEnabled: Boolean = true) {
    private val minLimit: OctavesNoise
    private val maxLimit: OctavesNoise
    private val mainNoise: OctavesNoise
    private val surfaceNoise: OctavesNoise
    private val decorationNoise = OctavesNoise(SharedSeedRandom(seed), 4)
    private val yOffsets = LegacyNetherPack.yOffsets()
    private val carver = NetherCaveCarver(0.2f)

    init {
        val r = SharedSeedRandom(seed)
        minLimit = OctavesNoise(r, 16)
        maxLimit = OctavesNoise(r, 16)
        mainNoise = OctavesNoise(r, 8)
        surfaceNoise = OctavesNoise(r, 4)
    }

    fun generate(chunkX: Int, chunkZ: Int): ChunkBuffer {
        val c = ChunkBuffer()
        fillNoise(c, chunkX, chunkZ)
        buildSurface(c, chunkX, chunkZ)
        if (carversEnabled) carve(c, chunkX, chunkZ)
        return c
    }

    private fun sampleNoise(x: Int, y: Int, z: Int): Double {
        var min = 0.0
        var max = 0.0
        var main = 0.0
        var scale = 1.0
        for (i in 0 until 16) {
            val nx = OctavesNoise.maintainPrecision(x * XZ_SCALE * scale)
            val ny = OctavesNoise.maintainPrecision(y * Y_SCALE * scale)
            val nz = OctavesNoise.maintainPrecision(z * XZ_SCALE * scale)
            val smear = Y_SCALE * scale
            min += minLimit.octave(i).sample(nx, ny, nz, smear, y * smear) / scale
            max += maxLimit.octave(i).sample(nx, ny, nz, smear, y * smear) / scale
            if (i < 8) {
                main += mainNoise.octave(i).sample(
                    OctavesNoise.maintainPrecision(x * XZ_MAIN * scale),
                    OctavesNoise.maintainPrecision(y * Y_MAIN * scale),
                    OctavesNoise.maintainPrecision(z * XZ_MAIN * scale),
                    Y_MAIN * scale, y * Y_MAIN * scale,
                ) / scale
            }
            scale /= 2.0
        }
        return MH.clampedLerp(min / 512.0, max / 512.0, (main / 10.0 + 1.0) / 2.0)
    }

    private fun column(nx: Int, nz: Int) = DoubleArray(NOISE_Y + 1) { i ->
        val d = sampleNoise(nx, i, nz) - yOffsets[i]
        if (i > TOP_SLIDE_START) MH.clampedLerp(d, -10.0, (i - TOP_SLIDE_START) / 3.0) else d
    }

    private fun fillNoise(c: ChunkBuffer, chunkX: Int, chunkZ: Int) {
        val cols = Array(5) { ix -> Array(5) { iz -> column(chunkX * 4 + ix, chunkZ * 4 + iz) } }
        for (cx in 0 until 4) for (cz in 0 until 4) for (cy in 0 until NOISE_Y) {
            val c00 = cols[cx][cz]
            val c01 = cols[cx][cz + 1]
            val c10 = cols[cx + 1][cz]
            val c11 = cols[cx + 1][cz + 1]
            for (dy in 0 until 8) {
                val fy = dy / 8.0
                val d00 = MH.lerp(fy, c00[cy], c00[cy + 1])
                val d10 = MH.lerp(fy, c10[cy], c10[cy + 1])
                val d01 = MH.lerp(fy, c01[cy], c01[cy + 1])
                val d11 = MH.lerp(fy, c11[cy], c11[cy + 1])
                val y = cy * 8 + dy
                for (dx in 0 until 4) {
                    val d0 = MH.lerp(dx / 4.0, d00, d10)
                    val d1 = MH.lerp(dx / 4.0, d01, d11)
                    for (dz in 0 until 4) {
                        c[cx * 4 + dx, y, cz * 4 + dz] = when {
                            MH.lerp(dz / 4.0, d0, d1) > 0.0 -> B.NETHERRACK
                            y < SEA_LEVEL -> B.LAVA
                            else -> B.AIR
                        }
                    }
                }
            }
        }
    }

    private fun buildSurface(c: ChunkBuffer, chunkX: Int, chunkZ: Int) {
        val rand = SharedSeedRandom()
        rand.setBaseChunkSeed(chunkX, chunkZ)
        for (lx in 0 until 16) for (lz in 0 until 16) {
            surfaceColumn(c, rand, lx, lz, chunkX * 16 + lx, chunkZ * 16 + lz)
        }
        // setBedrock: x が最内ループ、天井が先
        for (lz in 0 until 16) for (lx in 0 until 16) {
            for (y in HEIGHT - 1 downTo HEIGHT - 5) if (y >= HEIGHT - 1 - rand.nextInt(5)) c[lx, y, lz] = B.BEDROCK
            for (y in 4 downTo 0) if (y <= rand.nextInt(5)) c[lx, y, lz] = B.BEDROCK
        }
    }

    /** NetherSurfaceBuilder.apply: 海面付近の砂利とソウルサンド */
    private fun surfaceColumn(c: ChunkBuffer, rand: Random, lx: Int, lz: Int, x: Int, z: Int) {
        val noise = surfaceNoise.getValue(x * 0.0625, z * 0.0625, 0.0, 0.0625, lx * 0.0625, false)
        val sx = x * 0.03125
        val sz = z * 0.03125
        // 1.15 の decorationNoise * 75 は、正規化しない実装では * 5 にあたる
        val soulSand = decorationNoise.getValue(sx, sz, 0.0, 0.0, 0.0, false) * 5.0 + rand.nextDouble() > 0.0
        val gravel = decorationNoise.getValue(sx, 109.0, sz, 0.0, 0.0, false) * 5.0 + rand.nextDouble() > 0.0
        val depth = (noise / 3.0 + 3.0 + rand.nextDouble() * 0.25).toInt()
        val sea = SEA_LEVEL + 1
        var run = -1
        var top = B.NETHERRACK
        var filler = B.NETHERRACK
        for (y in HEIGHT - 1 downTo 0) {
            val b = c[lx, y, lz]
            if (B.isAir(b)) {
                run = -1
                continue
            }
            if (b != B.NETHERRACK) continue
            if (run == -1) {
                if (depth <= 0) {
                    top = B.CAVE_AIR
                    filler = B.NETHERRACK
                } else if (y in sea - 4..sea + 1) {
                    top = if (soulSand) B.SOUL_SAND else if (gravel) B.GRAVEL else B.NETHERRACK
                    filler = if (soulSand) B.SOUL_SAND else B.NETHERRACK
                }
                if (y < sea && B.isAir(top)) top = B.LAVA
                run = depth
                c[lx, y, lz] = if (y >= sea - 1) top else filler
            } else if (run > 0) {
                run--
                c[lx, y, lz] = filler
            }
        }
    }

    private fun carve(c: ChunkBuffer, chunkX: Int, chunkZ: Int) {
        val rand = SharedSeedRandom()
        val ctx = CarveContext(c, chunkX, chunkZ, SEA_LEVEL, BitSet(32768)) { _, _ -> error("ネザーのカーバーはバイオームを参照しない") }
        for (ox in chunkX - 8..chunkX + 8) for (oz in chunkZ - 8..chunkZ + 8) {
            rand.setLargeFeatureSeed(seed, ox, oz)
            if (carver.shouldCarve(rand)) carver.carve(ctx, rand, ox, oz)
        }
    }

    companion object {
        const val HEIGHT = 128
        const val SEA_LEVEL = 32
        private const val NOISE_Y = 16
        private const val TOP_SLIDE_START = 13
        private const val XZ_SCALE = 684.412
        private const val Y_SCALE = 2053.236
        private const val XZ_MAIN = 8.555150000000001
        private const val Y_MAIN = 34.2206
    }
}
