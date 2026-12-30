package net.azisaba.legacyworld.noise

import java.util.Random
import kotlin.math.sqrt

/**
 * 1.15.2 の MathHelper / 乱数 / ノイズ実装の移植。
 * 計算順序や float/double の使い分けはバニラに合わせている(結果を一致させるため)。
 */
object MH {
    private val SIN = FloatArray(65536) { kotlin.math.sin(it * Math.PI * 2.0 / 65536.0).toFloat() }

    fun sin(v: Float): Float = SIN[(v * 10430.378f).toInt() and 65535]
    fun cos(v: Float): Float = SIN[(v * 10430.378f + 16384.0f).toInt() and 65535]
    fun sqrtF(v: Float): Float = sqrt(v.toDouble()).toFloat()

    fun floor(d: Double): Int {
        val i = d.toInt()
        return if (d < i.toDouble()) i - 1 else i
    }

    fun lfloor(d: Double): Long {
        val l = d.toLong()
        return if (d < l.toDouble()) l - 1L else l
    }

    fun lerp(t: Double, a: Double, b: Double): Double = a + t * (b - a)

    fun clampedLerp(lower: Double, upper: Double, slide: Double): Double = when {
        slide < 0.0 -> lower
        slide > 1.0 -> upper
        else -> lerp(slide, lower, upper)
    }

    fun clamp(v: Double, min: Double, max: Double): Double = if (v < min) min else if (v > max) max else v

    fun lerp2(x: Double, y: Double, a: Double, b: Double, c: Double, d: Double): Double =
        lerp(y, lerp(x, a, b), lerp(x, c, d))

    fun lerp3(
        x: Double, y: Double, z: Double,
        d000: Double, d100: Double, d010: Double, d110: Double,
        d001: Double, d101: Double, d011: Double, d111: Double,
    ): Double = lerp(z, lerp2(x, y, d000, d100, d010, d110), lerp2(x, y, d001, d101, d011, d111))

    fun perlinFade(t: Double): Double = t * t * t * (t * (t * 6.0 - 15.0) + 10.0)

    /** FastRandom.mix (LCG ミキサ) */
    fun mix(left: Long, right: Long): Long {
        var l = left
        l *= l * 6364136223846793005L + 1442695040888963407L
        return l + right
    }
}

/** net.minecraft.util.SharedSeedRandom 相当 */
class SharedSeedRandom(seed: Long = 0L) : Random(seed) {
    fun skip(n: Int) {
        repeat(n) { next(1) }
    }

    fun setBaseChunkSeed(x: Int, z: Int): Long {
        val s = x.toLong() * 341873128712L + z.toLong() * 132897987541L
        setSeed(s)
        return s
    }

    fun setLargeFeatureSeed(baseSeed: Long, x: Int, z: Int): Long {
        setSeed(baseSeed)
        val i = nextLong()
        val j = nextLong()
        val k = x.toLong() * i xor z.toLong() * j xor baseSeed
        setSeed(k)
        return k
    }
}

private val GRADS = arrayOf(
    intArrayOf(1, 1, 0), intArrayOf(-1, 1, 0), intArrayOf(1, -1, 0), intArrayOf(-1, -1, 0),
    intArrayOf(1, 0, 1), intArrayOf(-1, 0, 1), intArrayOf(1, 0, -1), intArrayOf(-1, 0, -1),
    intArrayOf(0, 1, 1), intArrayOf(0, -1, 1), intArrayOf(0, 1, -1), intArrayOf(0, -1, -1),
    intArrayOf(1, 1, 0), intArrayOf(0, -1, 1), intArrayOf(-1, 1, 0), intArrayOf(0, -1, -1),
)

private fun processGrad(g: IntArray, x: Double, y: Double, z: Double): Double =
    g[0].toDouble() * x + g[1].toDouble() * y + g[2].toDouble() * z

/** ImprovedNoiseGenerator (Perlin) */
class ImprovedNoise(rand: Random) {
    val xo: Double = rand.nextDouble() * 256.0
    val yo: Double = rand.nextDouble() * 256.0
    val zo: Double = rand.nextDouble() * 256.0
    private val p = ByteArray(256) { it.toByte() }

    init {
        for (k in 0 until 256) {
            val j = rand.nextInt(256 - k)
            val b = p[k]
            p[k] = p[j + k]
            p[j + k] = b
        }
    }

    private fun perm(i: Int): Int = p[i and 255].toInt() and 255

    fun sample(x: Double, y: Double, z: Double, yScale: Double, yBound: Double): Double {
        val d0 = x + xo
        val d1 = y + yo
        val d2 = z + zo
        val i = MH.floor(d0)
        val j = MH.floor(d1)
        val k = MH.floor(d2)
        val d3 = d0 - i
        val d4 = d1 - j
        val d5 = d2 - k
        val d6 = MH.perlinFade(d3)
        val d7 = MH.perlinFade(d4)
        val d8 = MH.perlinFade(d5)
        val d9 = if (yScale != 0.0) {
            val d10 = minOf(yBound, d4)
            MH.floor(d10 / yScale).toDouble() * yScale
        } else 0.0
        return sampleAt(i, j, k, d3, d4 - d9, d5, d6, d7, d8)
    }

    private fun grad(h: Int, x: Double, y: Double, z: Double) = processGrad(GRADS[h and 15], x, y, z)

    private fun sampleAt(
        x: Int, y: Int, z: Int, fx: Double, fy: Double, fz: Double, u: Double, v: Double, w: Double,
    ): Double {
        val i = perm(x) + y
        val j = perm(i) + z
        val k = perm(i + 1) + z
        val l = perm(x + 1) + y
        val i1 = perm(l) + z
        val j1 = perm(l + 1) + z
        val d0 = grad(perm(j), fx, fy, fz)
        val d1 = grad(perm(i1), fx - 1.0, fy, fz)
        val d2 = grad(perm(k), fx, fy - 1.0, fz)
        val d3 = grad(perm(j1), fx - 1.0, fy - 1.0, fz)
        val d4 = grad(perm(j + 1), fx, fy, fz - 1.0)
        val d5 = grad(perm(i1 + 1), fx - 1.0, fy, fz - 1.0)
        val d6 = grad(perm(k + 1), fx, fy - 1.0, fz - 1.0)
        val d7 = grad(perm(j1 + 1), fx - 1.0, fy - 1.0, fz - 1.0)
        return MH.lerp3(u, v, w, d0, d1, d2, d3, d4, d5, d6, d7)
    }
}

/**
 * OctavesNoiseGenerator。1.14 形式(非正規化: 振幅 1,2,4,...)で実装している。
 * 1.15 は正規化して呼び出し側で定数倍しているが、数学的に同値。
 */
class OctavesNoise(rand: Random, count: Int) {
    private val octaves = Array(count) { ImprovedNoise(rand) }

    /** getOctaveNoise(i): 生成順の i 番目(周波数の高い順)。末尾から数えるのは 1.16 以降 */
    fun octave(i: Int): ImprovedNoise = octaves[i]

    fun getValue(x: Double, y: Double, z: Double, yScale: Double, yBound: Double, useOrigin: Boolean): Double {
        var d0 = 0.0
        var d1 = 1.0
        for (g in octaves) {
            d0 += g.sample(
                maintainPrecision(x * d1),
                if (useOrigin) -g.yo else maintainPrecision(y * d1),
                maintainPrecision(z * d1),
                yScale * d1, yBound * d1,
            ) / d1
            d1 /= 2.0
        }
        return d0
    }

    companion object {
        fun maintainPrecision(d: Double): Double = d - MH.lfloor(d / 3.3554432E7 + 0.5).toDouble() * 3.3554432E7
    }
}

private val SQRT3 = sqrt(3.0)
private val F2 = 0.5 * (SQRT3 - 1.0)
private val G2 = (3.0 - SQRT3) / 6.0

/** SimplexNoiseGenerator (2D のみ使用) */
class SimplexNoise(rand: Random) {
    val xo: Double = rand.nextDouble() * 256.0
    val yo: Double = rand.nextDouble() * 256.0
    @Suppress("unused")
    val zo: Double = rand.nextDouble() * 256.0
    private val p = IntArray(512)

    init {
        for (i in 0 until 256) p[i] = i
        for (l in 0 until 256) {
            val j = rand.nextInt(256 - l)
            val k = p[l]
            p[l] = p[j + l]
            p[j + l] = k
        }
    }

    private fun perm(i: Int) = p[i and 255]

    private fun contrib(g: Int, x: Double, y: Double, z: Double, offset: Double): Double {
        var d1 = offset - x * x - y * y - z * z
        return if (d1 < 0.0) 0.0 else {
            d1 *= d1
            d1 * d1 * processGrad(GRADS[g], x, y, z)
        }
    }

    fun getValue(x: Double, y: Double): Double {
        val d0 = (x + y) * F2
        val i = MH.floor(x + d0)
        val j = MH.floor(y + d0)
        val d1 = (i + j).toDouble() * G2
        val d2 = i.toDouble() - d1
        val d3 = j.toDouble() - d1
        val d4 = x - d2
        val d5 = y - d3
        val k: Int
        val l: Int
        if (d4 > d5) { k = 1; l = 0 } else { k = 0; l = 1 }
        val d6 = d4 - k.toDouble() + G2
        val d7 = d5 - l.toDouble() + G2
        val d8 = d4 - 1.0 + 2.0 * G2
        val d9 = d5 - 1.0 + 2.0 * G2
        val i1 = i and 255
        val j1 = j and 255
        val k1 = perm(i1 + perm(j1)) % 12
        val l1 = perm(i1 + k + perm(j1 + l)) % 12
        val i2 = perm(i1 + 1 + perm(j1 + 1)) % 12
        val d10 = contrib(k1, d4, d5, 0.0, 0.5)
        val d11 = contrib(l1, d6, d7, 0.0, 0.5)
        val d12 = contrib(i2, d8, d9, 0.0, 0.5)
        return 70.0 * (d10 + d11 + d12)
    }
}

/** PerlinNoiseGenerator (オクターブ Simplex)。1.14 形式(非正規化) */
class PerlinNoise(rand: Random, count: Int) {
    private val levels = Array(count) { SimplexNoise(rand) }

    fun getValue(x: Double, y: Double, useOffsets: Boolean): Double {
        var d0 = 0.0
        var d1 = 1.0
        for (g in levels) {
            d0 += g.getValue(x * d1 + (if (useOffsets) g.xo else 0.0), y * d1 + (if (useOffsets) g.yo else 0.0)) / d1
            d1 /= 2.0
        }
        return d0
    }

    /** INoiseGenerator.noiseAt */
    fun noiseAt(x: Double, y: Double): Double = getValue(x, y, true) * 0.55
}
