package net.azisaba.legacyworld.biome

import com.google.common.hash.Hashing
import net.azisaba.legacyworld.noise.MH
import java.util.concurrent.ConcurrentHashMap

/**
 * 1:4 解像度("noise biome")のバイオーム供給元。タイル単位でキャッシュする。
 * スレッドセーフ(ワールド生成は並列に呼ばれる)。
 */
class LegacyBiomeSource(seed: Long) {
    private val layer = OverworldLayers.build(seed)
    private val hashedSeed = Hashing.sha256().hashLong(seed).asLong()
    private val cache = ConcurrentHashMap<Long, IntArray>()

    private fun tile(tx: Int, tz: Int): IntArray {
        val key = (tx.toLong() shl 32) or (tz.toLong() and 0xffffffffL)
        cache[key]?.let { return it }
        val data = layer.area(tx shl TILE_SHIFT, tz shl TILE_SHIFT, TILE, TILE)
        if (cache.size > MAX_TILES) cache.clear()
        cache[key] = data
        return data
    }

    /** quart 座標 (block >> 2) のバイオーム ID */
    fun noiseBiome(qx: Int, qz: Int): Int =
        tile(qx shr TILE_SHIFT, qz shr TILE_SHIFT)[(qz and TILE_MASK) * TILE + (qx and TILE_MASK)]

    /** 矩形取得(チャンク生成用) */
    fun noiseArea(qx: Int, qz: Int, w: Int, h: Int): IntArray = IntArray(w * h) { noiseBiome(qx + it % w, qz + it / w) }

    /**
     * ブロック座標のバイオーム(ColumnFuzzedBiomeMagnifier = y 無視の FuzzedBiomeMagnifier)。
     * [lookup] は quart 座標→ID。
     */
    inline fun blockBiome(x: Int, z: Int, lookup: (Int, Int) -> Int): Int {
        val i = x - 2
        val j = -2
        val k = z - 2
        val l = i shr 2
        val i1 = j shr 2
        val j1 = k shr 2
        val d0 = (i and 3) / 4.0
        val d1 = (j and 3) / 4.0
        val d2 = (k and 3) / 4.0
        var best = 0
        var bestD = Double.MAX_VALUE
        for (k1 in 0 until 8) {
            val fx = (k1 and 4) == 0
            val fy = (k1 and 2) == 0
            val fz = (k1 and 1) == 0
            val d = cornerDistance(
                if (fx) l else l + 1, if (fy) i1 else i1 + 1, if (fz) j1 else j1 + 1,
                if (fx) d0 else d0 - 1.0, if (fy) d1 else d1 - 1.0, if (fz) d2 else d2 - 1.0,
            )
            if (k1 == 0 || bestD > d) { best = k1; bestD = d }
        }
        return lookup(if ((best and 4) == 0) l else l + 1, if ((best and 1) == 0) j1 else j1 + 1)
    }

    fun cornerDistance(x: Int, y: Int, z: Int, sx: Double, sy: Double, sz: Double): Double {
        var s = MH.mix(hashedSeed, x.toLong())
        s = MH.mix(s, y.toLong())
        s = MH.mix(s, z.toLong())
        s = MH.mix(s, x.toLong())
        s = MH.mix(s, y.toLong())
        s = MH.mix(s, z.toLong())
        val d0 = rnd(s)
        s = MH.mix(s, hashedSeed)
        val d1 = rnd(s)
        s = MH.mix(s, hashedSeed)
        val d2 = rnd(s)
        return sq(sz + d2) + sq(sy + d1) + sq(sx + d0)
    }

    private fun rnd(s: Long): Double = (Math.floorMod(s shr 24, 1024L).toInt() / 1024.0 - 0.5) * 0.9
    private fun sq(d: Double) = d * d

    companion object {
        const val TILE_SHIFT = 5
        const val TILE = 1 shl TILE_SHIFT
        const val TILE_MASK = TILE - 1
        const val MAX_TILES = 4096
    }
}
