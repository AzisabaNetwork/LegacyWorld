package net.azisaba.legacyworld.biome

import net.azisaba.legacyworld.gen.B

enum class Category { NONE, TAIGA, EXTREME_HILLS, JUNGLE, MESA, PLAINS, SAVANNA, ICY, BEACH, FOREST, OCEAN, DESERT, RIVER, SWAMP, MUSHROOM }

enum class SurfaceType { DEFAULT, MOUNTAIN, SHATTERED_SAVANNA, GRAVELLY_MOUNTAIN, GIANT_TREE_TAIGA, SWAMP, BADLANDS, WOODED_BADLANDS, ERODED_BADLANDS, FROZEN_OCEAN }

/** SurfaceBuilderConfig (top / under / underwater) */
data class SurfaceConfig(val top: Int, val under: Int, val underwater: Int)

object Configs {
    val GRASS = SurfaceConfig(B.GRASS_BLOCK, B.DIRT, B.GRAVEL)
    val STONE = SurfaceConfig(B.STONE, B.STONE, B.GRAVEL)
    val COARSE = SurfaceConfig(B.COARSE_DIRT, B.DIRT, B.GRAVEL)
    val PODZOL = SurfaceConfig(B.PODZOL, B.DIRT, B.GRAVEL)
    val GRAVEL = SurfaceConfig(B.GRAVEL, B.GRAVEL, B.GRAVEL)
    val GRASS_SAND = SurfaceConfig(B.GRASS_BLOCK, B.DIRT, B.SAND)
    val MYCELIUM = SurfaceConfig(B.MYCELIUM, B.DIRT, B.GRAVEL)
    val BADLANDS = SurfaceConfig(B.RED_SAND, B.WHITE_TERRACOTTA, B.GRAVEL)
    val SAND = SurfaceConfig(B.SAND, B.SAND, B.GRAVEL)
    val FULL_SAND = SurfaceConfig(B.SAND, B.SAND, B.SAND)
    val SNOW = SurfaceConfig(B.SNOW_BLOCK, B.DIRT, B.GRAVEL)
}

/**
 * 1.15.2 のオーバーワールドバイオーム定義。
 * [modern] は 1.21 側でクライアント/装飾に使うバイオームキー(1.18 で消えたものは近いものへ寄せる)。
 */
enum class LegacyBiome(
    val id: Int,
    val depth: Float,
    val scale: Float,
    val temperature: Float,
    val category: Category,
    val snow: Boolean,
    val surface: SurfaceType,
    val config: SurfaceConfig,
    val modern: String,
    val parentId: Int = -1,
) {
    OCEAN(0, -1.0f, 0.1f, 0.5f, Category.OCEAN, false, SurfaceType.DEFAULT, Configs.GRASS, "ocean"),
    PLAINS(1, 0.125f, 0.05f, 0.8f, Category.PLAINS, false, SurfaceType.DEFAULT, Configs.GRASS, "plains"),
    DESERT(2, 0.125f, 0.05f, 2.0f, Category.DESERT, false, SurfaceType.DEFAULT, Configs.SAND, "desert"),
    MOUNTAINS(3, 1.0f, 0.5f, 0.2f, Category.EXTREME_HILLS, false, SurfaceType.MOUNTAIN, Configs.GRASS, "windswept_hills"),
    FOREST(4, 0.1f, 0.2f, 0.7f, Category.FOREST, false, SurfaceType.DEFAULT, Configs.GRASS, "forest"),
    TAIGA(5, 0.2f, 0.2f, 0.25f, Category.TAIGA, false, SurfaceType.DEFAULT, Configs.GRASS, "taiga"),
    SWAMP(6, -0.2f, 0.1f, 0.8f, Category.SWAMP, false, SurfaceType.SWAMP, Configs.GRASS, "swamp"),
    RIVER(7, -0.5f, 0.0f, 0.5f, Category.RIVER, false, SurfaceType.DEFAULT, Configs.GRASS, "river"),
    FROZEN_OCEAN(10, -1.0f, 0.1f, 0.0f, Category.OCEAN, true, SurfaceType.FROZEN_OCEAN, Configs.GRASS, "frozen_ocean"),
    FROZEN_RIVER(11, -0.5f, 0.0f, 0.0f, Category.RIVER, true, SurfaceType.DEFAULT, Configs.GRASS, "frozen_river"),
    SNOWY_TUNDRA(12, 0.125f, 0.05f, 0.0f, Category.ICY, true, SurfaceType.DEFAULT, Configs.GRASS, "snowy_plains"),
    SNOWY_MOUNTAINS(13, 0.45f, 0.3f, 0.0f, Category.ICY, true, SurfaceType.DEFAULT, Configs.GRASS, "snowy_plains"),
    MUSHROOM_FIELDS(14, 0.2f, 0.3f, 0.9f, Category.MUSHROOM, false, SurfaceType.DEFAULT, Configs.MYCELIUM, "mushroom_fields"),
    MUSHROOM_FIELD_SHORE(15, 0.0f, 0.025f, 0.9f, Category.MUSHROOM, false, SurfaceType.DEFAULT, Configs.MYCELIUM, "mushroom_fields"),
    BEACH(16, 0.0f, 0.025f, 0.8f, Category.BEACH, false, SurfaceType.DEFAULT, Configs.SAND, "beach"),
    DESERT_HILLS(17, 0.45f, 0.3f, 2.0f, Category.DESERT, false, SurfaceType.DEFAULT, Configs.SAND, "desert"),
    WOODED_HILLS(18, 0.45f, 0.3f, 0.7f, Category.FOREST, false, SurfaceType.DEFAULT, Configs.GRASS, "forest"),
    TAIGA_HILLS(19, 0.45f, 0.3f, 0.25f, Category.TAIGA, false, SurfaceType.DEFAULT, Configs.GRASS, "taiga"),
    MOUNTAIN_EDGE(20, 0.8f, 0.3f, 0.2f, Category.EXTREME_HILLS, false, SurfaceType.MOUNTAIN, Configs.GRASS, "windswept_hills"),
    JUNGLE(21, 0.1f, 0.2f, 0.95f, Category.JUNGLE, false, SurfaceType.DEFAULT, Configs.GRASS, "jungle"),
    JUNGLE_HILLS(22, 0.45f, 0.3f, 0.95f, Category.JUNGLE, false, SurfaceType.DEFAULT, Configs.GRASS, "jungle"),
    JUNGLE_EDGE(23, 0.1f, 0.2f, 0.95f, Category.JUNGLE, false, SurfaceType.DEFAULT, Configs.GRASS, "sparse_jungle"),
    DEEP_OCEAN(24, -1.8f, 0.1f, 0.5f, Category.OCEAN, false, SurfaceType.DEFAULT, Configs.GRASS, "deep_ocean"),
    STONE_SHORE(25, 0.1f, 0.8f, 0.2f, Category.NONE, false, SurfaceType.DEFAULT, Configs.STONE, "stony_shore"),
    SNOWY_BEACH(26, 0.0f, 0.025f, 0.05f, Category.BEACH, true, SurfaceType.DEFAULT, Configs.SAND, "snowy_beach"),
    BIRCH_FOREST(27, 0.1f, 0.2f, 0.6f, Category.FOREST, false, SurfaceType.DEFAULT, Configs.GRASS, "birch_forest"),
    BIRCH_FOREST_HILLS(28, 0.45f, 0.3f, 0.6f, Category.FOREST, false, SurfaceType.DEFAULT, Configs.GRASS, "birch_forest"),
    DARK_FOREST(29, 0.1f, 0.2f, 0.7f, Category.FOREST, false, SurfaceType.DEFAULT, Configs.GRASS, "dark_forest"),
    SNOWY_TAIGA(30, 0.2f, 0.2f, -0.5f, Category.TAIGA, true, SurfaceType.DEFAULT, Configs.GRASS, "snowy_taiga"),
    SNOWY_TAIGA_HILLS(31, 0.45f, 0.3f, -0.5f, Category.TAIGA, true, SurfaceType.DEFAULT, Configs.GRASS, "snowy_taiga"),
    GIANT_TREE_TAIGA(32, 0.2f, 0.2f, 0.3f, Category.TAIGA, false, SurfaceType.GIANT_TREE_TAIGA, Configs.GRASS, "old_growth_pine_taiga"),
    GIANT_TREE_TAIGA_HILLS(33, 0.45f, 0.3f, 0.3f, Category.TAIGA, false, SurfaceType.GIANT_TREE_TAIGA, Configs.GRASS, "old_growth_pine_taiga"),
    WOODED_MOUNTAINS(34, 1.0f, 0.5f, 0.2f, Category.EXTREME_HILLS, false, SurfaceType.MOUNTAIN, Configs.GRASS, "windswept_forest"),
    SAVANNA(35, 0.125f, 0.05f, 1.2f, Category.SAVANNA, false, SurfaceType.DEFAULT, Configs.GRASS, "savanna"),
    SAVANNA_PLATEAU(36, 1.5f, 0.025f, 1.0f, Category.SAVANNA, false, SurfaceType.DEFAULT, Configs.GRASS, "savanna_plateau"),
    BADLANDS(37, 0.1f, 0.2f, 2.0f, Category.MESA, false, SurfaceType.BADLANDS, Configs.BADLANDS, "badlands"),
    WOODED_BADLANDS_PLATEAU(38, 1.5f, 0.025f, 2.0f, Category.MESA, false, SurfaceType.WOODED_BADLANDS, Configs.BADLANDS, "wooded_badlands"),
    BADLANDS_PLATEAU(39, 1.5f, 0.025f, 2.0f, Category.MESA, false, SurfaceType.BADLANDS, Configs.BADLANDS, "badlands"),
    WARM_OCEAN(44, -1.0f, 0.1f, 0.5f, Category.OCEAN, false, SurfaceType.DEFAULT, Configs.FULL_SAND, "warm_ocean"),
    LUKEWARM_OCEAN(45, -1.0f, 0.1f, 0.5f, Category.OCEAN, false, SurfaceType.DEFAULT, Configs.GRASS_SAND, "lukewarm_ocean"),
    COLD_OCEAN(46, -1.0f, 0.1f, 0.5f, Category.OCEAN, false, SurfaceType.DEFAULT, Configs.GRASS, "cold_ocean"),
    DEEP_WARM_OCEAN(47, -1.8f, 0.1f, 0.5f, Category.OCEAN, false, SurfaceType.DEFAULT, Configs.FULL_SAND, "warm_ocean"),
    DEEP_LUKEWARM_OCEAN(48, -1.8f, 0.1f, 0.5f, Category.OCEAN, false, SurfaceType.DEFAULT, Configs.GRASS_SAND, "deep_lukewarm_ocean"),
    DEEP_COLD_OCEAN(49, -1.8f, 0.1f, 0.5f, Category.OCEAN, false, SurfaceType.DEFAULT, Configs.GRASS, "deep_cold_ocean"),
    DEEP_FROZEN_OCEAN(50, -1.8f, 0.1f, 0.5f, Category.OCEAN, false, SurfaceType.FROZEN_OCEAN, Configs.GRASS, "deep_frozen_ocean"),
    SUNFLOWER_PLAINS(129, 0.125f, 0.05f, 0.8f, Category.PLAINS, false, SurfaceType.DEFAULT, Configs.GRASS, "sunflower_plains", 1),
    DESERT_LAKES(130, 0.225f, 0.25f, 2.0f, Category.DESERT, false, SurfaceType.DEFAULT, Configs.SAND, "desert", 2),
    GRAVELLY_MOUNTAINS(131, 1.0f, 0.5f, 0.2f, Category.EXTREME_HILLS, false, SurfaceType.GRAVELLY_MOUNTAIN, Configs.GRASS, "windswept_gravelly_hills", 3),
    FLOWER_FOREST(132, 0.1f, 0.4f, 0.7f, Category.FOREST, false, SurfaceType.DEFAULT, Configs.GRASS, "flower_forest", 4),
    TAIGA_MOUNTAINS(133, 0.3f, 0.4f, 0.25f, Category.TAIGA, false, SurfaceType.DEFAULT, Configs.GRASS, "taiga", 5),
    SWAMP_HILLS(134, -0.1f, 0.3f, 0.8f, Category.SWAMP, false, SurfaceType.SWAMP, Configs.GRASS, "swamp", 6),
    ICE_SPIKES(140, 0.425f, 0.45f, 0.0f, Category.ICY, true, SurfaceType.DEFAULT, Configs.SNOW, "ice_spikes", 12),
    MODIFIED_JUNGLE(149, 0.2f, 0.4f, 0.95f, Category.JUNGLE, false, SurfaceType.DEFAULT, Configs.GRASS, "jungle", 21),
    MODIFIED_JUNGLE_EDGE(151, 0.2f, 0.4f, 0.95f, Category.JUNGLE, false, SurfaceType.DEFAULT, Configs.GRASS, "sparse_jungle", 23),
    TALL_BIRCH_FOREST(155, 0.2f, 0.4f, 0.6f, Category.FOREST, false, SurfaceType.DEFAULT, Configs.GRASS, "old_growth_birch_forest", 27),
    TALL_BIRCH_HILLS(156, 0.55f, 0.5f, 0.6f, Category.FOREST, false, SurfaceType.DEFAULT, Configs.GRASS, "old_growth_birch_forest", 28),
    DARK_FOREST_HILLS(157, 0.2f, 0.4f, 0.7f, Category.FOREST, false, SurfaceType.DEFAULT, Configs.GRASS, "dark_forest", 29),
    SNOWY_TAIGA_MOUNTAINS(158, 0.3f, 0.4f, -0.5f, Category.TAIGA, true, SurfaceType.DEFAULT, Configs.GRASS, "snowy_taiga", 30),
    GIANT_SPRUCE_TAIGA(160, 0.2f, 0.2f, 0.25f, Category.TAIGA, false, SurfaceType.GIANT_TREE_TAIGA, Configs.GRASS, "old_growth_spruce_taiga", 32),
    GIANT_SPRUCE_TAIGA_HILLS(161, 0.2f, 0.2f, 0.25f, Category.TAIGA, false, SurfaceType.GIANT_TREE_TAIGA, Configs.GRASS, "old_growth_spruce_taiga", 33),
    MODIFIED_GRAVELLY_MOUNTAINS(162, 1.0f, 0.5f, 0.2f, Category.EXTREME_HILLS, false, SurfaceType.GRAVELLY_MOUNTAIN, Configs.GRASS, "windswept_gravelly_hills", 34),
    SHATTERED_SAVANNA(163, 0.3625f, 1.225f, 1.1f, Category.SAVANNA, false, SurfaceType.SHATTERED_SAVANNA, Configs.GRASS, "windswept_savanna", 35),
    SHATTERED_SAVANNA_PLATEAU(164, 1.05f, 1.2125f, 1.0f, Category.SAVANNA, false, SurfaceType.SHATTERED_SAVANNA, Configs.GRASS, "windswept_savanna", 36),
    ERODED_BADLANDS(165, 0.1f, 0.2f, 2.0f, Category.MESA, false, SurfaceType.ERODED_BADLANDS, Configs.BADLANDS, "eroded_badlands", 37),
    MODIFIED_WOODED_BADLANDS_PLATEAU(166, 0.45f, 0.3f, 2.0f, Category.MESA, false, SurfaceType.WOODED_BADLANDS, Configs.BADLANDS, "wooded_badlands", 38),
    MODIFIED_BADLANDS_PLATEAU(167, 0.45f, 0.3f, 2.0f, Category.MESA, false, SurfaceType.BADLANDS, Configs.BADLANDS, "badlands", 39),
    BAMBOO_JUNGLE(168, 0.1f, 0.2f, 0.95f, Category.JUNGLE, false, SurfaceType.DEFAULT, Configs.GRASS, "bamboo_jungle"),
    BAMBOO_JUNGLE_HILLS(169, 0.45f, 0.3f, 0.95f, Category.JUNGLE, false, SurfaceType.DEFAULT, Configs.GRASS, "bamboo_jungle");

    val isMutation: Boolean get() = parentId >= 0

    /** TempCategory: OCEAN / COLD / MEDIUM / WARM */
    val tempCategory: Int
        get() = when {
            category == Category.OCEAN -> 0
            temperature < 0.2f -> 1
            temperature < 1.0f -> 2
            else -> 3
        }

    companion object {
        private val BY_ID = arrayOfNulls<LegacyBiome>(256).also { arr -> entries.forEach { arr[it.id] = it } }
        private val MUTATION = IntArray(256) { -1 }.also { arr -> entries.filter { it.isMutation }.forEach { arr[it.parentId] = it.id } }

        fun byId(id: Int): LegacyBiome? = if (id in 0..255) BY_ID[id] else null

        /** Layer.func_215738_a と同じく不明 ID は OCEAN にフォールバック */
        fun of(id: Int): LegacyBiome = byId(id) ?: OCEAN

        /** Biome.getMutationForBiome の ID 版。無ければ -1 */
        fun mutationOf(id: Int): Int = if (id in 0..255) MUTATION[id] else -1
    }
}
