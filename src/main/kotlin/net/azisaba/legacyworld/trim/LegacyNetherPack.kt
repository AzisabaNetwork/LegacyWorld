package net.azisaba.legacyworld.trim

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import java.util.logging.Logger
import kotlin.math.PI
import kotlin.math.cos

/**
 * 1.15.2 までのネザーを、バニラ 1.21 の定義を書き換えて再現するデータパックの部品。
 *
 * ノイズ本体(old_blended_noise)のパラメータと乱数の順序は 1.15.2 と 1.21 で同じで、違うのは高さ方向のオフセットだけ。
 * 1.15.2 は cos カーブで 3 層に分かれた地形を作っていたので、final_density をその式に置き換える。
 * 同じシードなら地形は 1.15.2 と一致する(洞窟・地表の砂利とソウルサンド・装飾の位置はバニラ 1.21 の処理なので一致しない)。
 *
 * バイオームは legacyworld:nether_wastes の 1 種類だけ。1.16 以降のバイオームは無く、
 * 構造物タグにはネザー要塞だけを足すので、砦の遺跡・荒廃したポータル・化石は生成されない。
 */
object LegacyNetherPack {
    private const val NAME = "legacy_nether"
    const val SETTINGS_ID = "${CaveTrimPack.NAMESPACE}:$NAME"
    const val BIOME_ID = "${CaveTrimPack.NAMESPACE}:nether_wastes"

    private const val VANILLA_BIOME_ID = "minecraft:nether_wastes"
    private const val VANILLA_SETTINGS = "data/minecraft/worldgen/noise_settings/nether.json"
    private const val VANILLA_BIOME = "data/minecraft/worldgen/biome/nether_wastes.json"
    private const val VANILLA_CARVER = "data/minecraft/worldgen/configured_carver/nether_cave.json"
    private const val CARVER_ID = "${CaveTrimPack.NAMESPACE}:nether_cave"
    private const val BASE_NOISE = "minecraft:nether/base_3d_noise"
    private const val TAGS = "data/minecraft/tags/worldgen/biome"

    /** 1.15.2 のネザーにあった装飾 */
    private val LEGACY_FEATURES = setOf(
        "spring_open", "patch_fire", "glowstone_extra", "glowstone", "brown_mushroom_nether", "red_mushroom_nether",
        "ore_magma", "spring_closed", "ore_quartz_nether", "spring_lava", "brown_mushroom_normal", "red_mushroom_normal",
    ).map { "minecraft:$it" }.toSet()

    /** 1.16 で追加された鉱石類 */
    private val MODERN_ORES = setOf(
        "ore_ancient_debris_large", "ore_debris_small", "ore_gold_nether", "ore_gravel_nether", "ore_blackstone",
    ).map { "minecraft:$it" }.toSet()

    /** 1.16 で追加されたモブ */
    private val MODERN_MOBS = setOf("minecraft:piglin", "minecraft:strider")

    data class Options(val modernOres: Boolean, val modernMobs: Boolean)

    /** 書き出すファイル (パス → JSON)。バニラ定義が想定と違えば null */
    fun files(options: Options, logger: Logger, readResource: (String) -> String?): Map<String, JsonElement>? {
        val settings = readResource(VANILLA_SETTINGS)?.let { JsonParser.parseString(it).asJsonObject }
        val biome = readResource(VANILLA_BIOME)?.let { JsonParser.parseString(it).asJsonObject }
        val carver = readResource(VANILLA_CARVER)?.let { JsonParser.parseString(it).asJsonObject }
        if (settings == null || biome == null || carver == null) {
            logger.severe("バニラのネザー定義が見つからないため、1.15 ネザーは作れませんでした")
            return null
        }
        settings.getAsJsonObject("noise_router").add("final_density", finalDensity())
        if (!renameBiome(settings.get("surface_rule"))) {
            logger.severe("ネザーの surface_rule に $VANILLA_BIOME_ID が見つかりません。1.15 ネザーの作成を中止します")
            return null
        }
        editBiome(biome, options)
        // 1.15.2 のカーバーは溶岩に触れる範囲を掘らないが、1.21 は掘るため、そのままだと海面下が溶岩で埋まった洞窟だらけになる。
        // 起点を海面(32)以上に限り、洞窟の総量が 1.15.2 と同程度になるよう確率を下げる(値は 1.15.2 の生成結果との比較で決めた)
        carver.getAsJsonObject("config").apply {
            addProperty("probability", 0.13)
            getAsJsonObject("y").add("min_inclusive", JsonObject().apply { addProperty("absolute", 32) })
        }

        val tag = JsonObject().apply {
            addProperty("replace", false)
            add("values", JsonArray().apply { add(BIOME_ID) })
        }
        return mapOf(
            "data/${CaveTrimPack.NAMESPACE}/worldgen/noise_settings/$NAME.json" to settings,
            "data/${CaveTrimPack.NAMESPACE}/worldgen/biome/nether_wastes.json" to biome,
            "data/${CaveTrimPack.NAMESPACE}/worldgen/configured_carver/nether_cave.json" to carver,
            // #is_nether に入れると荒廃したポータルも生成されるため、必要なタグにだけ足す
            "$TAGS/has_structure/nether_fortress.json" to tag,
            "$TAGS/spawns_warm_variant_frogs.json" to tag,
            "$TAGS/spawns_warm_variant_farm_animals.json" to tag,
        )
    }

    /** ワールドプリセットの minecraft:the_nether に入れるディメンション定義 */
    fun dimension() = JsonObject().apply {
        addProperty("type", "minecraft:the_nether")
        add("generator", JsonObject().apply {
            addProperty("type", "minecraft:noise")
            addProperty("settings", SETTINGS_ID)
            add("biome_source", JsonObject().apply {
                addProperty("type", "minecraft:fixed")
                addProperty("biome", BIOME_ID)
            })
        })
    }

    /** NetherLevelSource.makeYOffsets: 格子 0..16 (8 ブロック間隔) の高さごとに密度から引く値 */
    fun yOffsets(): DoubleArray = DoubleArray(17) { i ->
        var offset = cos(i * PI * 6.0 / 17.0) * 2.0
        val edge = 4.0 - minOf(i, 16 - i)
        if (edge > 0.0) offset -= edge * edge * edge * 10.0
        offset
    }

    /**
     * 1.15.2 の (ノイズ - yOffsets) と天井付近のスライド(格子 13 から 16 にかけて -10 へ)。
     * 1.21 のノイズは 1/128 に正規化されているので定数も 1/128 にする。
     * interpolated の中は格子点でしか評価されないため、スプラインは各格子点の値さえ合っていればよい。
     */
    private fun finalDensity(): JsonObject {
        val offsets = JsonObject().apply {
            addProperty("type", "minecraft:spline")
            add("spline", JsonObject().apply {
                add("coordinate", gradient(0, 0.0, 128, 16.0))
                add("points", JsonArray().apply {
                    yOffsets().forEachIndexed { i, offset ->
                        add(JsonObject().apply {
                            addProperty("location", i)
                            addProperty("value", (-offset / 128.0).toFloat())
                            addProperty("derivative", 0)
                        })
                    }
                })
            })
        }
        val terrain = op("add", JsonPrimitive(BASE_NOISE), offsets)
        val slid = op(
            "add",
            op("mul", gradient(104, 1.0, 128, 0.0), terrain),
            op("mul", JsonPrimitive(-10.0 / 128.0), gradient(104, 0.0, 128, 1.0)),
        )
        val interpolated = wrap("interpolated", wrap("blend_density", slid))
        val density = wrap("squeeze", op("mul", JsonPrimitive(0.64), interpolated))
        // 1.21 の岩盤は固体ブロックにしか置かれないので、天井に穴が開かないよう Y=127 を必ず固体にする
        return op("max", density, gradient(126, -1.0, 127, 1.0))
    }

    private fun op(type: String, a: JsonElement, b: JsonElement) = JsonObject().apply {
        addProperty("type", "minecraft:$type")
        add("argument1", a)
        add("argument2", b)
    }

    private fun wrap(type: String, arg: JsonElement) = JsonObject().apply {
        addProperty("type", "minecraft:$type")
        add("argument", arg)
    }

    private fun gradient(fromY: Int, fromValue: Double, toY: Int, toValue: Double) = JsonObject().apply {
        addProperty("type", "minecraft:y_clamped_gradient")
        addProperty("from_y", fromY)
        addProperty("to_y", toY)
        addProperty("from_value", fromValue)
        addProperty("to_value", toValue)
    }

    /** surface_rule 内の biome_is を自前のバイオームに向ける。1 箇所も無ければ false */
    private fun renameBiome(e: JsonElement): Boolean {
        var found = false
        when (e) {
            is JsonObject -> for ((_, v) in e.entrySet()) found = renameBiome(v) || found
            is JsonArray -> for (i in 0 until e.size()) {
                val v = e.get(i)
                if (v.isJsonPrimitive && v.asString == VANILLA_BIOME_ID) {
                    e.set(i, JsonPrimitive(BIOME_ID))
                    found = true
                } else found = renameBiome(v) || found
            }
            else -> {}
        }
        return found
    }

    private fun editBiome(biome: JsonObject, options: Options) {
        biome.addProperty("carvers", CARVER_ID)
        val keep = if (options.modernOres) LEGACY_FEATURES + MODERN_ORES else LEGACY_FEATURES
        for (step in biome.getAsJsonArray("features")) step.asJsonArray.removeAll { it.asString !in keep }
        if (!options.modernMobs) {
            for ((_, spawners) in biome.getAsJsonObject("spawners").entrySet()) {
                spawners.asJsonArray.removeAll { it.asJsonObject.get("type").asString in MODERN_MOBS }
            }
        }
    }
}
