package net.azisaba.legacyworld

import io.papermc.paper.registry.RegistryAccess
import io.papermc.paper.registry.RegistryKey
import net.azisaba.legacyworld.biome.LegacyBiome
import net.azisaba.legacyworld.gen.B
import net.azisaba.legacyworld.gen.ChunkBuffer
import net.azisaba.legacyworld.gen.LegacyTerrain
import net.azisaba.legacyworld.gen.NetherTerrain
import net.azisaba.legacyworld.trim.LegacyNetherPack
import org.bukkit.HeightMap
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.World
import org.bukkit.block.Biome
import org.bukkit.generator.BiomeProvider
import org.bukkit.generator.BlockPopulator
import org.bukkit.generator.ChunkGenerator
import org.bukkit.generator.LimitedRegion
import org.bukkit.generator.WorldInfo
import java.util.Random
import java.util.concurrent.ConcurrentHashMap

/**
 * 1.15.2 の地形を Y=0..255 (ネザーは Y=0..127) に生成するジェネレーター。エンドはバニラのまま。
 * Y<0 は空気のまま(岩盤の下は奈落)。ノイズ洞窟・帯水層・鉱脈は存在しない。
 * 装飾(木・鉱石・草花)・構造物・モブはバニラ 1.21 に任せる。
 */
class LegacyChunkGenerator(private val settings: LegacySettings) : ChunkGenerator() {
    private val terrains = ConcurrentHashMap<Long, LegacyTerrain>()
    private val netherTerrains = ConcurrentHashMap<Long, NetherTerrain>()

    fun terrain(info: WorldInfo): LegacyTerrain = terrains.computeIfAbsent(info.seed) { LegacyTerrain(it, settings.carvers) }

    private fun netherTerrain(info: WorldInfo): NetherTerrain =
        netherTerrains.computeIfAbsent(info.seed) { NetherTerrain(it, settings.carvers) }

    override fun generateNoise(worldInfo: WorldInfo, random: Random, chunkX: Int, chunkZ: Int, chunkData: ChunkData) {
        val buf = when (worldInfo.environment) {
            World.Environment.THE_END -> return
            World.Environment.NETHER -> netherTerrain(worldInfo).generate(chunkX, chunkZ)
            else -> terrain(worldInfo).generate(chunkX, chunkZ)
        }
        val mats = B.MATERIALS
        val minY = maxOf(0, chunkData.minHeight)
        val maxY = minOf(ChunkBuffer.HEIGHT, chunkData.maxHeight)
        for (x in 0 until 16) for (z in 0 until 16) {
            // 同じブロックの連続区間ごとにまとめて書き込む
            var y = minY
            while (y < maxY) {
                val b = buf[x, y, z]
                var end = y + 1
                while (end < maxY && buf[x, end, z] == b) end++
                if (b != B.AIR) chunkData.setRegion(x, y, z, x + 1, end, z + 1, mats[b])
                y = end
            }
        }
    }

    override fun getBaseHeight(worldInfo: WorldInfo, random: Random, x: Int, z: Int, heightMap: HeightMap): Int {
        when (worldInfo.environment) {
            World.Environment.THE_END -> throw UnsupportedOperationException() // サーバーがバニラの値を使う
            World.Environment.NETHER -> return NetherTerrain.HEIGHT // 岩盤の天井
            else -> {}
        }
        val includeWater = when (heightMap) {
            HeightMap.OCEAN_FLOOR, HeightMap.OCEAN_FLOOR_WG -> false
            else -> true
        }
        return terrain(worldInfo).baseHeight(x, z, includeWater)
    }

    override fun getDefaultPopulators(world: World): List<BlockPopulator> =
        if (world.environment == World.Environment.NORMAL) listOf(FluidSettler) else emptyList()

    override fun getDefaultBiomeProvider(worldInfo: WorldInfo): BiomeProvider? = when (worldInfo.environment) {
        World.Environment.THE_END -> null
        World.Environment.NETHER -> LegacyNetherBiomeProvider
        else -> LegacyBiomeProvider(this)
    }

    override fun isParallelCapable() = true
    override fun shouldGenerateNoise(worldInfo: WorldInfo, random: Random, chunkX: Int, chunkZ: Int) = isEnd(worldInfo)
    override fun shouldGenerateSurface(worldInfo: WorldInfo, random: Random, chunkX: Int, chunkZ: Int) = isEnd(worldInfo)
    override fun shouldGenerateCaves(worldInfo: WorldInfo, random: Random, chunkX: Int, chunkZ: Int) = isEnd(worldInfo)
    override fun shouldGenerateDecorations() = settings.decorations
    override fun shouldGenerateMobs() = true
    override fun shouldGenerateStructures() = settings.structures

    private fun isEnd(info: WorldInfo) = info.environment == World.Environment.THE_END
}

/** ネザー全体を 1 バイオームにする。データパックがあれば 1.15 相当の装飾を持つ独自バイオームを使う */
object LegacyNetherBiomeProvider : BiomeProvider() {
    private val biome: Biome by lazy {
        val registry = RegistryAccess.registryAccess().getRegistry(RegistryKey.BIOME)
        registry.get(NamespacedKey.fromString(LegacyNetherPack.BIOME_ID)!!) ?: Biome.NETHER_WASTES
    }

    override fun getBiome(worldInfo: WorldInfo, x: Int, y: Int, z: Int): Biome = biome
    override fun getBiomes(worldInfo: WorldInfo): List<Biome> = listOf(biome)
}

class LegacyBiomeProvider(private val generator: LegacyChunkGenerator) : BiomeProvider() {
    override fun getBiome(worldInfo: WorldInfo, x: Int, y: Int, z: Int): Biome {
        val id = generator.terrain(worldInfo).biomes.noiseBiome(x shr 2, z shr 2)
        return modern(LegacyBiome.of(id))
    }

    override fun getBiomes(worldInfo: WorldInfo): List<Biome> = LegacyBiome.entries.map { modern(it) }.distinct()

    companion object {
        private val CACHE = ConcurrentHashMap<LegacyBiome, Biome>()

        fun modern(b: LegacyBiome): Biome = CACHE.computeIfAbsent(b) {
            RegistryAccess.registryAccess().getRegistry(RegistryKey.BIOME).get(NamespacedKey.minecraft(it.modern))
                ?: error("Biome minecraft:${it.modern} not found")
        }
    }
}

/**
 * 1.15 のカーバーはチャンク内の水しか見ずに掘るため、チャンク境界で海と空洞が接し、
 * 流れない水の壁や水面の穴ができる。空気に接する水/溶岩に流体更新を予約して自然に流れさせる。
 */
object FluidSettler : BlockPopulator() {
    private val NEIGHBORS = arrayOf(intArrayOf(0, -1, 0), intArrayOf(1, 0, 0), intArrayOf(-1, 0, 0), intArrayOf(0, 0, 1), intArrayOf(0, 0, -1))

    override fun populate(worldInfo: WorldInfo, random: Random, chunkX: Int, chunkZ: Int, region: LimitedRegion) {
        val sx = chunkX shl 4
        val sz = chunkZ shl 4
        // 生成した水・溶岩は海面(63)より下にしか無い
        for (x in sx until sx + 16) for (z in sz until sz + 16) for (y in 0 until LegacyTerrain.SEA_LEVEL) {
            val type = region.getType(x, y, z)
            if (type != Material.WATER && type != Material.LAVA) continue
            for (n in NEIGHBORS) {
                val nx = x + n[0]
                val ny = y + n[1]
                val nz = z + n[2]
                if (ny < 0 || !region.isInRegion(nx, ny, nz)) continue
                if (region.getType(nx, ny, nz).isAir) {
                    region.scheduleFluidUpdate(x, y, z)
                    break
                }
            }
        }
    }
}
