package net.azisaba.legacyworld.biome

import net.azisaba.legacyworld.noise.ImprovedNoise
import net.azisaba.legacyworld.noise.MH
import java.util.Random

/*
 * 1.15.2 の GenLayer (LayerUtil.buildOverworldProcedure) を矩形単位の計算に置き換えた移植。
 * 各レイヤーは [area] で (x..x+w-1, z..z+h-1) の値を out[j * w + i] に返す。
 */

private const val OCEAN = 0
private const val PLAINS = 1
private const val DESERT = 2
private const val MOUNTAINS = 3
private const val FOREST = 4
private const val TAIGA = 5
private const val SWAMP = 6
private const val RIVER = 7
private const val FROZEN_OCEAN = 10
private const val FROZEN_RIVER = 11
private const val SNOWY_TUNDRA = 12
private const val SNOWY_MOUNTAINS = 13
private const val MUSHROOM_FIELDS = 14
private const val MUSHROOM_FIELD_SHORE = 15
private const val BEACH = 16
private const val DESERT_HILLS = 17
private const val WOODED_HILLS = 18
private const val TAIGA_HILLS = 19
private const val MOUNTAIN_EDGE = 20
private const val JUNGLE = 21
private const val JUNGLE_HILLS = 22
private const val JUNGLE_EDGE = 23
private const val DEEP_OCEAN = 24
private const val STONE_SHORE = 25
private const val SNOWY_BEACH = 26
private const val BIRCH_FOREST = 27
private const val BIRCH_FOREST_HILLS = 28
private const val DARK_FOREST = 29
private const val SNOWY_TAIGA = 30
private const val SNOWY_TAIGA_HILLS = 31
private const val GIANT_TREE_TAIGA = 32
private const val GIANT_TREE_TAIGA_HILLS = 33
private const val WOODED_MOUNTAINS = 34
private const val SAVANNA = 35
private const val SAVANNA_PLATEAU = 36
private const val BADLANDS = 37
private const val WOODED_BADLANDS_PLATEAU = 38
private const val BADLANDS_PLATEAU = 39
private const val WARM_OCEAN = 44
private const val LUKEWARM_OCEAN = 45
private const val COLD_OCEAN = 46
private const val DEEP_WARM_OCEAN = 47
private const val DEEP_LUKEWARM_OCEAN = 48
private const val DEEP_COLD_OCEAN = 49
private const val DEEP_FROZEN_OCEAN = 50
private const val SUNFLOWER_PLAINS = 129
private const val BAMBOO_JUNGLE = 168
private const val BAMBOO_JUNGLE_HILLS = 169

internal fun isOcean(id: Int) = id == WARM_OCEAN || id == LUKEWARM_OCEAN || id == OCEAN || id == COLD_OCEAN ||
    id == FROZEN_OCEAN || id == DEEP_WARM_OCEAN || id == DEEP_LUKEWARM_OCEAN || id == DEEP_OCEAN ||
    id == DEEP_COLD_OCEAN || id == DEEP_FROZEN_OCEAN

internal fun isShallowOcean(id: Int) = id == WARM_OCEAN || id == LUKEWARM_OCEAN || id == OCEAN ||
    id == COLD_OCEAN || id == FROZEN_OCEAN

private fun areSimilar(a: Int, b: Int): Boolean {
    if (a == b) return true
    val ba = LegacyBiome.byId(a) ?: return false
    val bb = LegacyBiome.byId(b) ?: return false
    return if (a != WOODED_BADLANDS_PLATEAU && a != BADLANDS_PLATEAU) {
        ba.category != Category.NONE && bb.category != Category.NONE && ba.category == bb.category
    } else {
        b == WOODED_BADLANDS_PLATEAU || b == BADLANDS_PLATEAU
    }
}

/** LazyAreaLayerContext の乱数部分 */
class LayerRand(val layerSeed: Long) {
    var s = 0L

    fun at(x: Int, z: Int): LayerRand {
        var i = layerSeed
        i = MH.mix(i, x.toLong())
        i = MH.mix(i, z.toLong())
        i = MH.mix(i, x.toLong())
        i = MH.mix(i, z.toLong())
        s = i
        return this
    }

    fun next(bound: Int): Int {
        val r = Math.floorMod(s shr 24, bound.toLong()).toInt()
        s = MH.mix(s, layerSeed)
        return r
    }

    fun pick(a: Int, b: Int) = if (next(2) == 0) a else b

    fun pick(a: Int, b: Int, c: Int, d: Int) = when (next(4)) {
        0 -> a
        1 -> b
        2 -> c
        else -> d
    }

    fun modeOrRandom(a: Int, b: Int, c: Int, d: Int): Int = when {
        b == c && c == d -> b
        a == b && a == c -> a
        a == b && a == d -> a
        a == c && a == d -> a
        a == b && c != d -> a
        a == c && b != d -> a
        a == d && b != c -> a
        b == c && a != d -> b
        b == d && a != c -> b
        c == d && a != b -> c
        else -> pick(a, b, c, d)
    }

    companion object {
        fun hash(worldSeed: Long, salt: Long): Long {
            var l = MH.mix(salt, salt)
            l = MH.mix(l, salt)
            l = MH.mix(l, salt)
            var m = MH.mix(worldSeed, l)
            m = MH.mix(m, l)
            return MH.mix(m, l)
        }
    }
}

abstract class Layer(worldSeed: Long, salt: Long) {
    protected val layerSeed = LayerRand.hash(worldSeed, salt)
    abstract fun area(x: Int, z: Int, w: Int, h: Int): IntArray
}

/** IslandLayer */
class IslandLayer(seed: Long, salt: Long) : Layer(seed, salt) {
    override fun area(x: Int, z: Int, w: Int, h: Int): IntArray {
        val r = LayerRand(layerSeed)
        return IntArray(w * h) { idx ->
            val ax = x + idx % w
            val az = z + idx / w
            r.at(ax, az)
            if (ax == 0 && az == 0) 1 else if (r.next(10) == 0) 1 else 0
        }
    }
}

/** OceanLayer (温度別海洋) */
class OceanLayer(seed: Long, salt: Long) : Layer(seed, salt) {
    private val noise = ImprovedNoise(Random(seed))

    override fun area(x: Int, z: Int, w: Int, h: Int): IntArray = IntArray(w * h) { idx ->
        val ax = x + idx % w
        val az = z + idx / w
        val d = noise.sample(ax / 8.0, az / 8.0, 0.0, 0.0, 0.0)
        when {
            d > 0.4 -> WARM_OCEAN
            d > 0.2 -> LUKEWARM_OCEAN
            d < -0.4 -> FROZEN_OCEAN
            d < -0.2 -> COLD_OCEAN
            else -> OCEAN
        }
    }
}

class ZoomLayer(seed: Long, salt: Long, private val parent: Layer, private val fuzzy: Boolean) : Layer(seed, salt) {
    override fun area(x: Int, z: Int, w: Int, h: Int): IntArray {
        val px = x shr 1
        val pz = z shr 1
        val pw = ((x + w) shr 1) - px + 1
        val ph = ((z + h) shr 1) - pz + 1
        val p = parent.area(px, pz, pw, ph)
        fun pv(qx: Int, qz: Int) = p[(qz - pz) * pw + (qx - px)]
        val r = LayerRand(layerSeed)
        val out = IntArray(w * h)
        for (j in 0 until h) for (i in 0 until w) {
            val ax = x + i
            val az = z + j
            val v0 = pv(ax shr 1, az shr 1)
            r.at(ax shr 1 shl 1, az shr 1 shl 1)
            val jx = ax and 1
            val kz = az and 1
            out[j * w + i] = if (jx == 0 && kz == 0) v0 else {
                val l = pv(ax shr 1, (az + 1) shr 1)
                val i1 = r.pick(v0, l)
                if (jx == 0 && kz == 1) i1 else {
                    val j1 = pv((ax + 1) shr 1, az shr 1)
                    val k1 = r.pick(v0, j1)
                    if (jx == 1 && kz == 0) k1 else {
                        val l1 = pv((ax + 1) shr 1, (az + 1) shr 1)
                        if (fuzzy) r.pick(v0, j1, l, l1) else r.modeOrRandom(v0, j1, l, l1)
                    }
                }
            }
        }
        return out
    }
}

/** IC0/IC1Transformer: 同座標の値のみを参照 */
class PointLayer(seed: Long, salt: Long, private val parent: Layer, private val f: (LayerRand, Int) -> Int) : Layer(seed, salt) {
    override fun area(x: Int, z: Int, w: Int, h: Int): IntArray {
        val p = parent.area(x, z, w, h)
        val r = LayerRand(layerSeed)
        for (idx in p.indices) {
            r.at(x + idx % w, z + idx / w)
            p[idx] = f(r, p[idx])
        }
        return p
    }
}

/** ICastleTransformer: f(rand, north, east, south, west, center) */
class CastleLayer(
    seed: Long, salt: Long, private val parent: Layer,
    private val f: (LayerRand, Int, Int, Int, Int, Int) -> Int,
) : Layer(seed, salt) {
    override fun area(x: Int, z: Int, w: Int, h: Int): IntArray {
        val pw = w + 2
        val p = parent.area(x - 1, z - 1, pw, h + 2)
        val r = LayerRand(layerSeed)
        val out = IntArray(w * h)
        for (j in 0 until h) for (i in 0 until w) {
            r.at(x + i, z + j)
            out[j * w + i] = f(
                r,
                p[j * pw + i + 1],
                p[(j + 1) * pw + i + 2],
                p[(j + 2) * pw + i + 1],
                p[(j + 1) * pw + i],
                p[(j + 1) * pw + i + 1],
            )
        }
        return out
    }
}

/** IBishopTransformer: f(rand, (-1,+1), (+1,+1), (+1,-1), (-1,-1), center) */
class BishopLayer(
    seed: Long, salt: Long, private val parent: Layer,
    private val f: (LayerRand, Int, Int, Int, Int, Int) -> Int,
) : Layer(seed, salt) {
    override fun area(x: Int, z: Int, w: Int, h: Int): IntArray {
        val pw = w + 2
        val p = parent.area(x - 1, z - 1, pw, h + 2)
        val r = LayerRand(layerSeed)
        val out = IntArray(w * h)
        for (j in 0 until h) for (i in 0 until w) {
            r.at(x + i, z + j)
            out[j * w + i] = f(
                r,
                p[(j + 2) * pw + i],
                p[(j + 2) * pw + i + 2],
                p[j * pw + i + 2],
                p[j * pw + i],
                p[(j + 1) * pw + i + 1],
            )
        }
        return out
    }
}

class HillsLayer(seed: Long, salt: Long, private val biomes: Layer, private val rivers: Layer) : Layer(seed, salt) {
    override fun area(x: Int, z: Int, w: Int, h: Int): IntArray {
        val pw = w + 2
        val b = biomes.area(x - 1, z - 1, pw, h + 2)
        val rv = rivers.area(x, z, w, h)
        val r = LayerRand(layerSeed)
        val out = IntArray(w * h)
        for (jj in 0 until h) for (ii in 0 until w) {
            r.at(x + ii, z + jj)
            val i = b[(jj + 1) * pw + ii + 1]
            val j = rv[jj * w + ii]
            out[jj * w + ii] = apply(r, i, j) { dx, dz -> b[(jj + 1 + dz) * pw + ii + 1 + dx] }
        }
        return out
    }

    private inline fun apply(r: LayerRand, i: Int, j: Int, n: (Int, Int) -> Int): Int {
        val k = (j - 2) % 29
        if (!isShallowOcean(i) && j >= 2 && k == 1) {
            val biome = LegacyBiome.byId(i)
            if (biome == null || !biome.isMutation) {
                val m = LegacyBiome.mutationOf(i)
                return if (m < 0) i else m
            }
        }
        if (r.next(3) == 0 || k == 0) {
            var l = i
            when {
                i == DESERT -> l = DESERT_HILLS
                i == FOREST -> l = WOODED_HILLS
                i == BIRCH_FOREST -> l = BIRCH_FOREST_HILLS
                i == DARK_FOREST -> l = PLAINS
                i == TAIGA -> l = TAIGA_HILLS
                i == GIANT_TREE_TAIGA -> l = GIANT_TREE_TAIGA_HILLS
                i == SNOWY_TAIGA -> l = SNOWY_TAIGA_HILLS
                i == PLAINS -> l = if (r.next(3) == 0) WOODED_HILLS else FOREST
                i == SNOWY_TUNDRA -> l = SNOWY_MOUNTAINS
                i == JUNGLE -> l = JUNGLE_HILLS
                i == BAMBOO_JUNGLE -> l = BAMBOO_JUNGLE_HILLS
                i == OCEAN -> l = DEEP_OCEAN
                i == LUKEWARM_OCEAN -> l = DEEP_LUKEWARM_OCEAN
                i == COLD_OCEAN -> l = DEEP_COLD_OCEAN
                i == FROZEN_OCEAN -> l = DEEP_FROZEN_OCEAN
                i == MOUNTAINS -> l = WOODED_MOUNTAINS
                i == SAVANNA -> l = SAVANNA_PLATEAU
                areSimilar(i, WOODED_BADLANDS_PLATEAU) -> l = BADLANDS
                (i == DEEP_OCEAN || i == DEEP_LUKEWARM_OCEAN || i == DEEP_COLD_OCEAN || i == DEEP_FROZEN_OCEAN) &&
                    r.next(3) == 0 -> l = if (r.next(2) == 0) PLAINS else FOREST
            }
            if (k == 0 && l != i) {
                val m = LegacyBiome.mutationOf(l)
                l = if (m < 0) i else m
            }
            if (l != i) {
                var c = 0
                if (areSimilar(n(0, -1), i)) c++
                if (areSimilar(n(1, 0), i)) c++
                if (areSimilar(n(-1, 0), i)) c++
                if (areSimilar(n(0, 1), i)) c++
                if (c >= 3) return l
            }
        }
        return i
    }
}

class MixRiverLayer(seed: Long, salt: Long, private val biomes: Layer, private val rivers: Layer) : Layer(seed, salt) {
    override fun area(x: Int, z: Int, w: Int, h: Int): IntArray {
        val b = biomes.area(x, z, w, h)
        val rv = rivers.area(x, z, w, h)
        for (idx in b.indices) {
            val i = b[idx]
            val j = rv[idx]
            b[idx] = if (isOcean(i)) i else if (j == RIVER) {
                if (i == SNOWY_TUNDRA) FROZEN_RIVER
                else if (i != MUSHROOM_FIELDS && i != MUSHROOM_FIELD_SHORE) j and 255
                else MUSHROOM_FIELD_SHORE
            } else i
        }
        return b
    }
}

class MixOceansLayer(seed: Long, salt: Long, private val biomes: Layer, private val oceans: Layer) : Layer(seed, salt) {
    override fun area(x: Int, z: Int, w: Int, h: Int): IntArray {
        val pw = w + 16
        val b = biomes.area(x - 8, z - 8, pw, h + 16)
        val o = oceans.area(x, z, w, h)
        val out = IntArray(w * h)
        for (jj in 0 until h) for (ii in 0 until w) {
            val i = b[(jj + 8) * pw + ii + 8]
            val j = o[jj * w + ii]
            out[jj * w + ii] = if (!isOcean(i)) i else run {
                var dx = -8
                while (dx <= 8) {
                    var dz = -8
                    while (dz <= 8) {
                        val k1 = b[(jj + 8 + dz) * pw + ii + 8 + dx]
                        if (!isOcean(k1)) {
                            if (j == WARM_OCEAN) return@run LUKEWARM_OCEAN
                            if (j == FROZEN_OCEAN) return@run COLD_OCEAN
                        }
                        dz += 4
                    }
                    dx += 4
                }
                if (i == DEEP_OCEAN) {
                    when (j) {
                        LUKEWARM_OCEAN -> return@run DEEP_LUKEWARM_OCEAN
                        OCEAN -> return@run DEEP_OCEAN
                        COLD_OCEAN -> return@run DEEP_COLD_OCEAN
                        FROZEN_OCEAN -> return@run DEEP_FROZEN_OCEAN
                    }
                }
                j
            }
        }
        return out
    }
}

/* ---------- 個別レイヤーのロジック ---------- */

private fun addIsland(r: LayerRand, a: Int, b: Int, c: Int, d: Int, center: Int): Int {
    if (!isShallowOcean(center) || isShallowOcean(d) && isShallowOcean(c) && isShallowOcean(a) && isShallowOcean(b)) {
        if (!isShallowOcean(center) && (isShallowOcean(d) || isShallowOcean(a) || isShallowOcean(c) || isShallowOcean(b)) && r.next(5) == 0) {
            if (isShallowOcean(d)) return if (center == 4) 4 else d
            if (isShallowOcean(a)) return if (center == 4) 4 else a
            if (isShallowOcean(c)) return if (center == 4) 4 else c
            if (isShallowOcean(b)) return if (center == 4) 4 else b
        }
        return center
    }
    var i = 1
    var j = 1
    if (!isShallowOcean(d) && r.next(i++) == 0) j = d
    if (!isShallowOcean(c) && r.next(i++) == 0) j = c
    if (!isShallowOcean(a) && r.next(i++) == 0) j = a
    if (!isShallowOcean(b) && r.next(i) == 0) j = b
    return if (r.next(3) == 0) j else if (j == 4) 4 else center
}

private val WARM_BIOMES = intArrayOf(DESERT, DESERT, DESERT, SAVANNA, SAVANNA, PLAINS)
private val MEDIUM_BIOMES = intArrayOf(FOREST, DARK_FOREST, MOUNTAINS, PLAINS, BIRCH_FOREST, SWAMP)
private val COLD_BIOMES = intArrayOf(FOREST, MOUNTAINS, TAIGA, PLAINS)
private val ICE_BIOMES = intArrayOf(SNOWY_TUNDRA, SNOWY_TUNDRA, SNOWY_TUNDRA, SNOWY_TAIGA)

private fun biomeLayer(r: LayerRand, value0: Int): Int {
    val special = (value0 and 3840) shr 8
    val value = value0 and -3841
    if (isOcean(value) || value == MUSHROOM_FIELDS) return value
    return when (value) {
        1 -> if (special > 0) (if (r.next(3) == 0) BADLANDS_PLATEAU else WOODED_BADLANDS_PLATEAU) else WARM_BIOMES[r.next(WARM_BIOMES.size)]
        2 -> if (special > 0) JUNGLE else MEDIUM_BIOMES[r.next(MEDIUM_BIOMES.size)]
        3 -> if (special > 0) GIANT_TREE_TAIGA else COLD_BIOMES[r.next(COLD_BIOMES.size)]
        4 -> ICE_BIOMES[r.next(ICE_BIOMES.size)]
        else -> MUSHROOM_FIELDS
    }
}

private fun canBeNeighbors(a: Int, b: Int): Boolean {
    if (areSimilar(a, b)) return true
    val ba = LegacyBiome.byId(a) ?: return false
    val bb = LegacyBiome.byId(b) ?: return false
    val c = ba.tempCategory
    val c1 = bb.tempCategory
    return c == c1 || c == 2 || c1 == 2
}

private fun edgeBiome(r: LayerRand, n: Int, e: Int, s: Int, w: Int, center: Int): Int {
    // checkEdge: 山は気候が隣り合えないバイオームに接するときだけ縁になる
    if (areSimilar(center, MOUNTAINS)) {
        val fits = canBeNeighbors(n, MOUNTAINS) && canBeNeighbors(e, MOUNTAINS) && canBeNeighbors(w, MOUNTAINS) && canBeNeighbors(s, MOUNTAINS)
        return if (fits) center else MOUNTAIN_EDGE
    }
    // checkEdgeStrict: 同種以外に接すれば縁になる
    fun strict(replace: Int, with: Int): Int? {
        if (center != replace) return null
        return if (areSimilar(n, replace) && areSimilar(e, replace) && areSimilar(w, replace) && areSimilar(s, replace)) center else with
    }
    strict(WOODED_BADLANDS_PLATEAU, BADLANDS)?.let { return it }
    strict(BADLANDS_PLATEAU, BADLANDS)?.let { return it }
    strict(GIANT_TREE_TAIGA, TAIGA)?.let { return it }
    if (center == DESERT && (n == SNOWY_TUNDRA || e == SNOWY_TUNDRA || w == SNOWY_TUNDRA || s == SNOWY_TUNDRA)) return WOODED_MOUNTAINS
    if (center == SWAMP) {
        if (n == DESERT || e == DESERT || w == DESERT || s == DESERT || n == SNOWY_TAIGA || e == SNOWY_TAIGA || w == SNOWY_TAIGA || s == SNOWY_TAIGA ||
            n == SNOWY_TUNDRA || e == SNOWY_TUNDRA || w == SNOWY_TUNDRA || s == SNOWY_TUNDRA
        ) return PLAINS
        if (n == JUNGLE || s == JUNGLE || e == JUNGLE || w == JUNGLE || n == BAMBOO_JUNGLE || s == BAMBOO_JUNGLE || e == BAMBOO_JUNGLE || w == BAMBOO_JUNGLE) return JUNGLE_EDGE
    }
    return center
}

private fun riverFilter(v: Int) = if (v >= 2) 2 + (v and 1) else v

private fun isJungleCompatible(id: Int): Boolean {
    if (LegacyBiome.byId(id)?.category == Category.JUNGLE) return true
    return id == JUNGLE_EDGE || id == JUNGLE || id == JUNGLE_HILLS || id == FOREST || id == TAIGA || isOcean(id)
}

private fun isMesa(id: Int) = LegacyBiome.byId(id)?.category == Category.MESA

private fun shore(r: LayerRand, n: Int, e: Int, s: Int, w: Int, center: Int): Int {
    val biome = LegacyBiome.byId(center)
    val anyOcean = isOcean(n) || isOcean(e) || isOcean(s) || isOcean(w)
    if (center == MUSHROOM_FIELDS) {
        if (isShallowOcean(n) || isShallowOcean(e) || isShallowOcean(s) || isShallowOcean(w)) return MUSHROOM_FIELD_SHORE
    } else if (biome != null && biome.category == Category.JUNGLE) {
        if (!isJungleCompatible(n) || !isJungleCompatible(e) || !isJungleCompatible(s) || !isJungleCompatible(w)) return JUNGLE_EDGE
        if (anyOcean) return BEACH
    } else if (center != MOUNTAINS && center != WOODED_MOUNTAINS && center != MOUNTAIN_EDGE) {
        if (biome != null && biome.snow) {
            if (!isOcean(center) && anyOcean) return SNOWY_BEACH
        } else if (center != BADLANDS && center != WOODED_BADLANDS_PLATEAU) {
            if (!isOcean(center) && center != RIVER && center != SWAMP && anyOcean) return BEACH
        } else if (!anyOcean && (!isMesa(n) || !isMesa(e) || !isMesa(s) || !isMesa(w))) {
            return DESERT
        }
    } else if (!isOcean(center) && anyOcean) {
        return STONE_SHORE
    }
    return center
}

private fun smooth(r: LayerRand, n: Int, e: Int, s: Int, w: Int, center: Int): Int {
    val flag = e == w
    val flag1 = n == s
    return if (flag == flag1) {
        if (flag) (if (r.next(2) == 0) w else n) else center
    } else if (flag) w else n
}

/** 1.15.2 オーバーワールド(デフォルト・biomeSize=4, riverSize=4)のバイオームスタックを構築する */
object OverworldLayers {
    fun build(seed: Long): Layer {
        fun zoom(salt: Long, p: Layer) = ZoomLayer(seed, salt, p, false)
        fun repeat(salt: Long, p: Layer, n: Int): Layer {
            var l = p
            for (i in 0 until n) l = zoom(salt + i, l)
            return l
        }
        fun land(salt: Long, p: Layer) = BishopLayer(seed, salt, p, ::addIsland)

        var f: Layer = IslandLayer(seed, 1L)
        f = ZoomLayer(seed, 2000L, f, true)
        f = land(1L, f)
        f = zoom(2001L, f)
        f = land(2L, f)
        f = land(50L, f)
        f = land(70L, f)
        f = CastleLayer(seed, 2L, f) { r, n, e, s, w, c ->
            if (isShallowOcean(c) && isShallowOcean(n) && isShallowOcean(e) && isShallowOcean(w) && isShallowOcean(s) && r.next(2) == 0) 1 else c
        }
        var oceans: Layer = OceanLayer(seed, 2L)
        oceans = repeat(2001L, oceans, 6)
        f = PointLayer(seed, 2L, f) { r, v ->
            if (isShallowOcean(v)) v else {
                val i = r.next(6)
                if (i == 0) 4 else if (i == 1) 3 else 1
            }
        }
        f = land(3L, f)
        f = CastleLayer(seed, 2L, f) { _, n, e, s, w, c ->
            if (c != 1 || n != 3 && e != 3 && w != 3 && s != 3 && n != 4 && e != 4 && w != 4 && s != 4) c else 2
        }
        f = CastleLayer(seed, 2L, f) { _, n, e, s, w, c ->
            if (c != 4 || n != 1 && e != 1 && w != 1 && s != 1 && n != 2 && e != 2 && w != 2 && s != 2) c else 3
        }
        f = PointLayer(seed, 3L, f) { r, v0 ->
            var v = v0
            if (!isShallowOcean(v) && r.next(13) == 0) v = v or ((1 + r.next(15)) shl 8 and 3840)
            v
        }
        f = zoom(2002L, f)
        f = zoom(2003L, f)
        f = land(4L, f)
        f = BishopLayer(seed, 5L, f) { r, a, b, c, d, center ->
            if (isShallowOcean(center) && isShallowOcean(d) && isShallowOcean(c) && isShallowOcean(a) && isShallowOcean(b) && r.next(100) == 0) MUSHROOM_FIELDS else center
        }
        f = CastleLayer(seed, 4L, f) { _, n, e, s, w, c ->
            if (isShallowOcean(c)) {
                var i = 0
                if (isShallowOcean(n)) i++
                if (isShallowOcean(e)) i++
                if (isShallowOcean(w)) i++
                if (isShallowOcean(s)) i++
                if (i > 3) when (c) {
                    WARM_OCEAN -> DEEP_WARM_OCEAN
                    LUKEWARM_OCEAN -> DEEP_LUKEWARM_OCEAN
                    OCEAN -> DEEP_OCEAN
                    COLD_OCEAN -> DEEP_COLD_OCEAN
                    FROZEN_OCEAN -> DEEP_FROZEN_OCEAN
                    else -> DEEP_OCEAN
                } else c
            } else c
        }

        var river: Layer = PointLayer(seed, 100L, f) { r, v -> if (isShallowOcean(v)) v else r.next(299999) + 2 }
        var biomes: Layer = PointLayer(seed, 200L, f, ::biomeLayer)
        biomes = PointLayer(seed, 1001L, biomes) { r, v -> if (r.next(10) == 0 && v == JUNGLE) BAMBOO_JUNGLE else v }
        biomes = repeat(1000L, biomes, 2)
        biomes = CastleLayer(seed, 1000L, biomes, ::edgeBiome)
        val hillsRiver = repeat(1000L, river, 2)
        biomes = HillsLayer(seed, 1000L, biomes, hillsRiver)
        river = repeat(1000L, river, 2)
        river = repeat(1000L, river, 4)
        river = CastleLayer(seed, 1L, river) { _, n, e, s, w, c ->
            val i = riverFilter(c)
            if (i == riverFilter(w) && i == riverFilter(n) && i == riverFilter(e) && i == riverFilter(s)) -1 else RIVER
        }
        river = CastleLayer(seed, 1000L, river, ::smooth)
        biomes = PointLayer(seed, 1001L, biomes) { r, v -> if (r.next(57) == 0 && v == PLAINS) SUNFLOWER_PLAINS else v }
        for (k in 0 until 4) {
            biomes = zoom(1000L + k, biomes)
            if (k == 0) biomes = land(3L, biomes)
            if (k == 1) biomes = CastleLayer(seed, 1000L, biomes, ::shore)
        }
        biomes = CastleLayer(seed, 1000L, biomes, ::smooth)
        biomes = MixRiverLayer(seed, 100L, biomes, river)
        biomes = MixOceansLayer(seed, 100L, biomes, oceans)
        return biomes
    }
}
