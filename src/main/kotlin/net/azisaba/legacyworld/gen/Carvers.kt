package net.azisaba.legacyworld.gen

import net.azisaba.legacyworld.biome.LegacyBiome
import net.azisaba.legacyworld.noise.MH
import java.util.BitSet
import java.util.Random

/**
 * 1.15.2 の WorldCarver (Cave / Canyon / UnderwaterCave / UnderwaterCanyon) の移植。
 * 1 チャンク分のバッファだけを書き換える(バニラと同じく周囲 8 チャンク分の起点を走査する)。
 */
class CarveContext(
    val chunk: ChunkBuffer,
    val chunkX: Int,
    val chunkZ: Int,
    val sea: Int,
    val mask: BitSet,
    val biomeAt: (Int, Int) -> LegacyBiome,
)

abstract class Carver(val probability: Float, protected val maxHeight: Int = 256) {

    fun shouldCarve(rand: Random): Boolean = rand.nextFloat() <= probability

    abstract fun carve(ctx: CarveContext, rand: Random, originX: Int, originZ: Int)

    protected open fun isCarvable(b: Int): Boolean = when (b) {
        B.STONE, B.DIRT, B.COARSE_DIRT, B.PODZOL, B.GRASS_BLOCK, B.SANDSTONE, B.RED_SANDSTONE,
        B.MYCELIUM, B.PACKED_ICE -> true
        else -> b in B.TERRACOTTA..B.LIGHT_GRAY_TERRACOTTA
    }

    protected open fun isBlockingLiquid(b: Int): Boolean = b == B.WATER

    /** func_222700_a: 範囲内に水(ネザーでは溶岩)があれば掘らない */
    protected open fun hasWater(ctx: CarveContext, minX: Int, maxX: Int, minY: Int, maxY: Int, minZ: Int, maxZ: Int): Boolean {
        for (i in minX until maxX) for (j in minZ until maxZ) {
            var k = minY - 1
            while (k <= maxY + 1) {
                if (k in 0..255 && isBlockingLiquid(ctx.chunk[i, k, j])) return true
                if (k != maxY + 1 && !(i == minX || i == maxX - 1 || j == minZ || j == maxZ - 1)) k = maxY
                k++
            }
        }
        return false
    }

    protected open fun isOutside(x: Double, y: Double, z: Double, yPos: Int): Boolean = y <= -0.7 || x * x + y * y + z * z >= 1.0

    /** func_227208_a_: 楕円体 1 個分を掘る */
    protected fun carveBlob(ctx: CarveContext, seed: Long, x: Double, y: Double, z: Double, rXZ: Double, rY: Double): Boolean {
        val random = Random(seed + ctx.chunkX.toLong() + ctx.chunkZ.toLong())
        val d0 = (ctx.chunkX * 16 + 8).toDouble()
        val d1 = (ctx.chunkZ * 16 + 8).toDouble()
        if (x < d0 - 16.0 - rXZ * 2.0 || z < d1 - 16.0 - rXZ * 2.0 || x > d0 + 16.0 + rXZ * 2.0 || z > d1 + 16.0 + rXZ * 2.0) return false
        val i = maxOf(MH.floor(x - rXZ) - ctx.chunkX * 16 - 1, 0)
        val j = minOf(MH.floor(x + rXZ) - ctx.chunkX * 16 + 1, 16)
        val k = maxOf(MH.floor(y - rY) - 1, 1)
        val l = minOf(MH.floor(y + rY) + 1, maxHeight - 8)
        val i1 = maxOf(MH.floor(z - rXZ) - ctx.chunkZ * 16 - 1, 0)
        val j1 = minOf(MH.floor(z + rXZ) - ctx.chunkZ * 16 + 1, 16)
        if (hasWater(ctx, i, j, k, l, i1, j1)) return false
        var flag = false
        for (k1 in i until j) {
            val l1 = k1 + ctx.chunkX * 16
            val d2 = (l1.toDouble() + 0.5 - x) / rXZ
            for (i2 in i1 until j1) {
                val j2 = i2 + ctx.chunkZ * 16
                val d3 = (j2.toDouble() + 0.5 - z) / rXZ
                if (d2 * d2 + d3 * d3 >= 1.0) continue
                val surface = BooleanArray(1)
                for (k2 in l downTo k + 1) {
                    val d4 = (k2.toDouble() - 0.5 - y) / rY
                    if (!isOutside(d2, d4, d3, k2)) {
                        flag = flag or carveBlock(ctx, random, l1, j2, k1, k2, i2, surface)
                    }
                }
            }
        }
        return flag
    }

    /** func_225556_a_ */
    protected open fun carveBlock(ctx: CarveContext, rand: Random, posX: Int, posZ: Int, x: Int, y: Int, z: Int, surface: BooleanArray): Boolean {
        val i = x or (z shl 4) or (y shl 8)
        if (ctx.mask.get(i)) return false
        ctx.mask.set(i)
        val c = ctx.chunk
        val state = c[x, y, z]
        val above = c[x, y + 1, z]
        if (state == B.GRASS_BLOCK || state == B.MYCELIUM) surface[0] = true
        if (!(isCarvable(state) || (state == B.SAND || state == B.GRAVEL) && above != B.WATER)) return false
        if (y < 11) {
            c[x, y, z] = B.LAVA
        } else {
            c[x, y, z] = B.CAVE_AIR
            if (surface[0] && y > 0 && c[x, y - 1, z] == B.DIRT) {
                c[x, y - 1, z] = ctx.biomeAt(posX, posZ).config.top
            }
        }
        return true
    }

    /** func_222702_a */
    protected fun inRange(ctx: CarveContext, x: Double, z: Double, idx: Int, endIdx: Int, radius: Float): Boolean {
        val d2 = x - (ctx.chunkX * 16 + 8)
        val d3 = z - (ctx.chunkZ * 16 + 8)
        val d4 = (endIdx - idx).toDouble()
        val d5 = (radius + 2.0f + 16.0f).toDouble()
        return d2 * d2 + d3 * d3 - d4 * d4 <= d5 * d5
    }
}

open class CaveCarver(probability: Float, maxHeight: Int = 256) : Carver(probability, maxHeight) {
    protected open val caveBound = 15
    protected open val tunnelHeightMul = 1.0

    protected open fun caveY(rand: Random): Int = rand.nextInt(rand.nextInt(120) + 8)

    protected open fun thickness(rand: Random): Float {
        var f = rand.nextFloat() * 2.0f + rand.nextFloat()
        if (rand.nextInt(10) == 0) f *= rand.nextFloat() * rand.nextFloat() * 3.0f + 1.0f
        return f
    }

    override fun carve(ctx: CarveContext, rand: Random, originX: Int, originZ: Int) {
        val i = (4 * 2 - 1) * 16
        val j = rand.nextInt(rand.nextInt(rand.nextInt(caveBound) + 1) + 1)
        for (k in 0 until j) {
            val d0 = (originX * 16 + rand.nextInt(16)).toDouble()
            val d1 = caveY(rand).toDouble()
            val d2 = (originZ * 16 + rand.nextInt(16)).toDouble()
            var l = 1
            if (rand.nextInt(4) == 0) {
                val f1 = 1.0f + rand.nextFloat() * 6.0f
                val rXZ = 1.5 + (MH.sin(Math.PI.toFloat() / 2f) * f1).toDouble()
                carveBlob(ctx, rand.nextLong(), d0 + 1.0, d1, d2, rXZ, rXZ * 0.5)
                l += rand.nextInt(4)
            }
            for (k1 in 0 until l) {
                val f = rand.nextFloat() * (Math.PI.toFloat() * 2f)
                val f3 = (rand.nextFloat() - 0.5f) / 4.0f
                val f2 = thickness(rand)
                val i1 = i - rand.nextInt(i / 4)
                tunnel(ctx, rand.nextLong(), d0, d1, d2, f2, f, f3, 0, i1, tunnelHeightMul)
            }
        }
    }

    private fun tunnel(
        ctx: CarveContext, seed: Long, x0: Double, y0: Double, z0: Double, radius: Float,
        pitch0: Float, yaw0: Float, startIdx: Int, endIdx: Int, heightMul: Double,
    ) {
        var x = x0
        var y = y0
        var z = z0
        var pitch = pitch0
        var yaw = yaw0
        val random = Random(seed)
        val i = random.nextInt(endIdx / 2) + endIdx / 4
        val flag = random.nextInt(6) == 0
        var f = 0.0f
        var f1 = 0.0f
        for (j in startIdx until endIdx) {
            val d0 = 1.5 + (MH.sin(Math.PI.toFloat() * j.toFloat() / endIdx.toFloat()) * radius).toDouble()
            val d1 = d0 * heightMul
            val f2 = MH.cos(yaw)
            x += (MH.cos(pitch) * f2).toDouble()
            y += MH.sin(yaw).toDouble()
            z += (MH.sin(pitch) * f2).toDouble()
            yaw *= if (flag) 0.92f else 0.7f
            yaw += f1 * 0.1f
            pitch += f * 0.1f
            f1 *= 0.9f
            f *= 0.75f
            f1 += (random.nextFloat() - random.nextFloat()) * random.nextFloat() * 2.0f
            f += (random.nextFloat() - random.nextFloat()) * random.nextFloat() * 4.0f
            if (j == i && radius > 1.0f) {
                tunnel(ctx, random.nextLong(), x, y, z, random.nextFloat() * 0.5f + 0.5f, pitch - Math.PI.toFloat() / 2f, yaw / 3.0f, j, endIdx, 1.0)
                tunnel(ctx, random.nextLong(), x, y, z, random.nextFloat() * 0.5f + 0.5f, pitch + Math.PI.toFloat() / 2f, yaw / 3.0f, j, endIdx, 1.0)
                return
            }
            if (random.nextInt(4) != 0) {
                if (!inRange(ctx, x, z, j, endIdx, radius)) return
                carveBlob(ctx, seed, x, y, z, d0, d1)
            }
        }
    }
}

/** HellCaveWorldCarver: ネザーの洞窟。溶岩に触れる範囲は掘らず、海面より下は溶岩で埋める */
class NetherCaveCarver(probability: Float) : CaveCarver(probability, 128) {
    override val caveBound = 10
    override val tunnelHeightMul = 5.0

    override fun caveY(rand: Random): Int = rand.nextInt(maxHeight)
    override fun thickness(rand: Random): Float = (rand.nextFloat() * 2.0f + rand.nextFloat()) * 2.0f
    override fun isCarvable(b: Int): Boolean = b == B.NETHERRACK
    override fun isBlockingLiquid(b: Int): Boolean = b == B.LAVA

    override fun carveBlock(ctx: CarveContext, rand: Random, posX: Int, posZ: Int, x: Int, y: Int, z: Int, surface: BooleanArray): Boolean {
        val i = x or (z shl 4) or (y shl 8)
        if (ctx.mask.get(i)) return false
        ctx.mask.set(i)
        if (!isCarvable(ctx.chunk[x, y, z])) return false
        ctx.chunk[x, y, z] = if (y < ctx.sea) B.LAVA else B.CAVE_AIR
        return true
    }
}

open class CanyonCarver(probability: Float) : Carver(probability) {
    // バニラではインスタンスフィールドだが、並列生成のためスレッドローカルにする
    private val widths = ThreadLocal.withInitial { FloatArray(1024) }

    override fun carve(ctx: CarveContext, rand: Random, originX: Int, originZ: Int) {
        val i = (4 * 2 - 1) * 16
        val d0 = (originX * 16 + rand.nextInt(16)).toDouble()
        val d1 = (rand.nextInt(rand.nextInt(40) + 8) + 20).toDouble()
        val d2 = (originZ * 16 + rand.nextInt(16)).toDouble()
        val f = rand.nextFloat() * (Math.PI.toFloat() * 2f)
        val f1 = (rand.nextFloat() - 0.5f) * 2.0f / 8.0f
        val f2 = (rand.nextFloat() * 2.0f + rand.nextFloat()) * 2.0f
        val j = i - rand.nextInt(i / 4)
        tunnel(ctx, rand.nextLong(), d0, d1, d2, f2, f, f1, 0, j, 3.0)
    }

    private fun tunnel(
        ctx: CarveContext, seed: Long, x0: Double, y0: Double, z0: Double, radius: Float,
        pitch0: Float, yaw0: Float, startIdx: Int, endIdx: Int, heightMul: Double,
    ) {
        var x = x0
        var y = y0
        var z = z0
        var pitch = pitch0
        var yaw = yaw0
        val random = Random(seed)
        val w = widths.get()
        var f = 1.0f
        for (i in 0 until 256) {
            if (i == 0 || random.nextInt(3) == 0) f = 1.0f + random.nextFloat() * random.nextFloat()
            w[i] = f * f
        }
        var f4 = 0.0f
        var f1 = 0.0f
        for (j in startIdx until endIdx) {
            var d0 = 1.5 + (MH.sin(j.toFloat() * Math.PI.toFloat() / endIdx.toFloat()) * radius).toDouble()
            var d1 = d0 * heightMul
            d0 *= random.nextFloat().toDouble() * 0.25 + 0.75
            d1 *= random.nextFloat().toDouble() * 0.25 + 0.75
            val f2 = MH.cos(yaw)
            val f3 = MH.sin(yaw)
            x += (MH.cos(pitch) * f2).toDouble()
            y += f3.toDouble()
            z += (MH.sin(pitch) * f2).toDouble()
            yaw *= 0.7f
            yaw += f1 * 0.05f
            pitch += f4 * 0.05f
            f1 *= 0.8f
            f4 *= 0.5f
            f1 += (random.nextFloat() - random.nextFloat()) * random.nextFloat() * 2.0f
            f4 += (random.nextFloat() - random.nextFloat()) * random.nextFloat() * 4.0f
            if (random.nextInt(4) != 0) {
                if (!inRange(ctx, x, z, j, endIdx, radius)) return
                carveBlob(ctx, seed, x, y, z, d0, d1)
            }
        }
    }

    override fun isOutside(x: Double, y: Double, z: Double, yPos: Int): Boolean =
        (x * x + z * z) * widths.get()[yPos - 1].toDouble() + y * y / 6.0 >= 1.0
}

/** UnderwaterCaveWorldCarver.func_222728_a の共通処理 */
private fun carveUnderwater(ctx: CarveContext, rand: Random, posX: Int, posZ: Int, x: Int, y: Int, z: Int, packedIce: Boolean): Boolean {
    if (y >= ctx.sea) return false
    val i = x or (z shl 4) or (y shl 8)
    if (ctx.mask.get(i)) return false
    ctx.mask.set(i)
    val c = ctx.chunk
    val state = c[x, y, z]
    if (!underwaterCarvable(state) && !(packedIce && state == B.PACKED_ICE)) return false
    if (y == 10) {
        c[x, y, z] = if (rand.nextFloat().toDouble() < 0.25) B.MAGMA_BLOCK else B.OBSIDIAN
        return true
    }
    if (y < 10) {
        c[x, y, z] = B.LAVA
        return false
    }
    // バニラは座標を使い回すため、水は「最後に調べたチャンク内の隣」に置かれる(1 つも調べていなければ自分)
    var wx = x
    var wz = z
    for ((dx, dz) in HORIZONTAL) {
        val j = posX + dx
        val k = posZ + dz
        if (j shr 4 != ctx.chunkX || k shr 4 != ctx.chunkZ) {
            c[wx, y, wz] = B.WATER
            return true
        }
        wx = j and 15
        wz = k and 15
        if (B.isAir(c[wx, y, wz])) {
            c[wx, y, wz] = B.WATER
            return true
        }
    }
    c[x, y, z] = B.WATER
    return true
}

// Direction.Plane.HORIZONTAL の順 (NORTH, EAST, SOUTH, WEST)
private val HORIZONTAL = arrayOf(0 to -1, 1 to 0, 0 to 1, -1 to 0)

private fun underwaterCarvable(b: Int): Boolean = when (b) {
    B.STONE, B.DIRT, B.COARSE_DIRT, B.PODZOL, B.GRASS_BLOCK, B.SANDSTONE, B.RED_SANDSTONE, B.MYCELIUM,
    B.SAND, B.GRAVEL, B.WATER, B.LAVA, B.OBSIDIAN, B.AIR, B.CAVE_AIR -> true
    else -> b in B.TERRACOTTA..B.LIGHT_GRAY_TERRACOTTA
}

class UnderwaterCaveCarver(probability: Float) : CaveCarver(probability) {
    override fun hasWater(ctx: CarveContext, minX: Int, maxX: Int, minY: Int, maxY: Int, minZ: Int, maxZ: Int) = false
    override fun carveBlock(ctx: CarveContext, rand: Random, posX: Int, posZ: Int, x: Int, y: Int, z: Int, surface: BooleanArray) =
        carveUnderwater(ctx, rand, posX, posZ, x, y, z, packedIce = true)
}

class UnderwaterCanyonCarver(probability: Float) : CanyonCarver(probability) {
    override fun hasWater(ctx: CarveContext, minX: Int, maxX: Int, minY: Int, maxY: Int, minZ: Int, maxZ: Int) = false
    override fun carveBlock(ctx: CarveContext, rand: Random, posX: Int, posZ: Int, x: Int, y: Int, z: Int, surface: BooleanArray) =
        carveUnderwater(ctx, rand, posX, posZ, x, y, z, packedIce = false)
}
