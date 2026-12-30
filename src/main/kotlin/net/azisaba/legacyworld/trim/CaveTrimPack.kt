package net.azisaba.legacyworld.trim

import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import java.nio.file.Files
import java.nio.file.Path
import java.util.Comparator
import java.util.logging.Logger

/**
 * バニラのオーバーワールド地形定義(noise_settings/overworld.json)から洞窟の項だけを取り除いた
 * 地形設定 legacyworld:trimmed を作り、ワールドタイプ(AMPLIFIED など)のプリセットをそれに差し替えるデータパックを書き出す。
 *
 * Paper は新規ワールド作成時だけワールドタイプのプリセットを参照し、結果を各ワールドの level.dat に保存する。
 * 以降の読み込みでは level.dat の設定が使われるので、このワールドタイプで作ったワールドだけに洞窟除去が効き、
 * メインワールドなど既存ワールドには影響しない。Multiverse 等の普通のワールド作成手段がそのまま使える。
 *
 * バニラの final_density はおおよそ
 *   min( squeeze( ... range_choice(sloped_cheese, [-inf, 1.5625) -> min(sloped_cheese, 5*entrances),
 *                                   else -> チーズ/スパゲッティ/ピラー洞窟 ) ... ), noodle )
 * という形なので、range_choice を sloped_cheese(地形本体)そのものに、外側の min(…, noodle) を中身に置き換える。
 * 地形の形・海・バイオーム・装飾・構造物・カーバー(昔ながらの洞窟と渓谷)はバニラのまま残る。
 */
object CaveTrimPack {
    const val NAMESPACE = "legacyworld"
    private const val SLOPED_CHEESE = "minecraft:overworld/sloped_cheese"
    private const val NOODLE = "minecraft:overworld/caves/noodle"
    private const val VANILLA_SETTINGS = "data/minecraft/worldgen/noise_settings/overworld.json"
    private const val VANILLA_DIMENSION_TYPE = "data/minecraft/dimension_type/overworld.json"
    private const val PRESET_NAME = "trimmed"

    /** 差し替えてよいワールドタイプ (プリセット名) */
    val PRESET_SLOTS = setOf("amplified", "large_biomes")

    /** Y<0 を削ったときの高さ (Y=0..319) */
    const val TRIMMED_HEIGHT = 320

    /** [trimOverworld] が false ならオーバーワールド、[nether] が null ならネザーはバニラのまま */
    data class Options(
        val presetSlot: String,
        val trimOverworld: Boolean,
        val nether: LegacyNetherPack.Options?,
        val disableOreVeins: Boolean,
        val removeBelowZero: Boolean,
    )

    /** サーバー内蔵のバニラ定義を読んでパックを書き出す。失敗時は null */
    fun write(dir: Path, options: Options, logger: Logger): Path? {
        if (options.presetSlot !in PRESET_SLOTS) {
            logger.severe("trim-caves.world-type '${options.presetSlot}' は使えません (${PRESET_SLOTS.joinToString()})")
            return null
        }
        val presetPath = "data/minecraft/worldgen/world_preset/${options.presetSlot}.json"
        val preset = readResource(presetPath)?.let { JsonParser.parseString(it).asJsonObject }
        if (preset == null) {
            logger.severe("バニラの $presetPath が見つからないため、データパックを作れませんでした")
            return null
        }
        // プリセットのうち有効なディメンションだけを差し替える(エンドは 1.15 から変わっていないのでバニラのまま)
        val dimensions = preset.getAsJsonObject("dimensions")
        val files = LinkedHashMap<String, JsonElement>()
        if (options.trimOverworld) {
            files += overworldFiles(options, logger) ?: return null
            dimensions.add("minecraft:overworld", overworldDimension(options))
        }
        if (options.nether != null) {
            files += LegacyNetherPack.files(options.nether, logger, ::readResource) ?: return null
            dimensions.add("minecraft:the_nether", LegacyNetherPack.dimension())
        }
        files[presetPath] = preset

        val (major, minor) = dataPackFormat()
        files["pack.mcmeta"] = JsonObject().apply {
            add("pack", JsonObject().apply {
                addProperty("description", "LegacyWorld: ノイズ洞窟の無いワールドタイプ・1.15 ネザー")
                addProperty("pack_format", major)
                add("min_format", JsonArray().apply { add(major); add(minor) })
                add("max_format", JsonArray().apply { add(major); add(minor) })
            })
        }
        val gson = GsonBuilder().setPrettyPrinting().create()

        // 前回の生成物が残らないよう作り直す
        if (Files.exists(dir)) Files.walk(dir).use { s -> s.sorted(Comparator.reverseOrder()).forEach(Files::delete) }
        for ((path, json) in files) {
            val file = dir.resolve(path)
            Files.createDirectories(file.parent)
            Files.writeString(file, gson.toJson(json))
        }
        return dir
    }

    private fun overworldFiles(options: Options, logger: Logger): Map<String, JsonElement>? {
        val settings = readResource(VANILLA_SETTINGS)?.let { JsonParser.parseString(it).asJsonObject } ?: run {
            logger.severe("バニラの地形定義が見つからないため、洞窟除去データパックを作れませんでした")
            return null
        }
        if (!trim(settings, logger)) return null
        if (options.disableOreVeins) settings.addProperty("ore_veins_enabled", false)
        val files = LinkedHashMap<String, JsonElement>()
        files["data/$NAMESPACE/worldgen/noise_settings/$PRESET_NAME.json"] = settings

        // Y<0 を削る: ディメンションと地形の範囲を Y=0..319 にする。
        // カーバー・鉱石・岩盤の高さは「最下層からの相対」指定なので自動で追従する。
        if (options.removeBelowZero) {
            val dimensionType = readResource(VANILLA_DIMENSION_TYPE)?.let { JsonParser.parseString(it).asJsonObject } ?: run {
                logger.severe("バニラの $VANILLA_DIMENSION_TYPE が見つからないため、Y<0 の削除はできませんでした")
                return null
            }
            dimensionType.addProperty("min_y", 0)
            dimensionType.addProperty("height", TRIMMED_HEIGHT)
            dimensionType.addProperty("logical_height", TRIMMED_HEIGHT)
            settings.getAsJsonObject("noise").apply {
                addProperty("min_y", 0)
                addProperty("height", TRIMMED_HEIGHT)
            }
            files["data/$NAMESPACE/dimension_type/$PRESET_NAME.json"] = dimensionType
        }
        return files
    }

    private fun overworldDimension(options: Options) = JsonObject().apply {
        val trimmedId = "$NAMESPACE:$PRESET_NAME"
        addProperty("type", if (options.removeBelowZero) trimmedId else "minecraft:overworld")
        add("generator", JsonObject().apply {
            addProperty("type", "minecraft:noise")
            addProperty("settings", trimmedId)
            add("biome_source", JsonObject().apply {
                addProperty("type", "minecraft:multi_noise")
                addProperty("preset", "minecraft:overworld")
            })
        })
    }

    /** settings の noise_router.final_density を書き換える。構造が想定と違えば false */
    fun trim(settings: JsonObject, logger: Logger): Boolean {
        val router = settings.getAsJsonObject("noise_router")
        var fd: JsonElement = router.get("final_density")

        // 外側の min(…, noodle) を外す
        if (fd is JsonObject && fd.str("type") == "minecraft:min" && fd.get("argument2").isRef(NOODLE)) {
            fd = fd.get("argument1")
        } else {
            logger.severe("final_density の形が想定と違います(ヌードル洞窟の min が見つからない)。洞窟除去を中止します")
            return false
        }
        // range_choice(sloped_cheese …) を sloped_cheese に置き換える
        var replaced = 0
        fd = replace(fd) { e ->
            if (e is JsonObject && e.str("type") == "minecraft:range_choice" && e.get("input").isRef(SLOPED_CHEESE)) {
                replaced++
                JsonPrimitive(SLOPED_CHEESE)
            } else null
        }
        if (replaced != 1) {
            logger.severe("final_density の形が想定と違います(洞窟の分岐が $replaced 個)。洞窟除去を中止します")
            return false
        }
        router.add("final_density", fd)
        return true
    }

    private fun replace(e: JsonElement, f: (JsonElement) -> JsonElement?): JsonElement {
        f(e)?.let { return it }
        when (e) {
            is JsonObject -> for (key in e.keySet().toList()) e.add(key, replace(e.get(key), f))
            is JsonArray -> for (i in 0 until e.size()) e.set(i, replace(e.get(i), f))
            else -> {}
        }
        return e
    }

    private fun JsonObject.str(key: String): String? = get(key)?.takeIf { it.isJsonPrimitive }?.asString
    private fun JsonElement?.isRef(id: String) = this != null && isJsonPrimitive && asJsonPrimitive.isString && asString == id

    private fun dataPackFormat(): Pair<Int, Int> {
        val json = readResource("version.json") ?: return 94 to 1
        val pv = JsonParser.parseString(json).asJsonObject.getAsJsonObject("pack_version") ?: return 94 to 1
        return pv.get("data_major").asInt to (pv.get("data_minor")?.asInt ?: 0)
    }

    private fun readResource(path: String): String? {
        // ブートストラップ時点では net.minecraft のクラスを触ってはいけない(静的初期化が走りサーバーが壊れる)。
        // サーバー jar と同じクラスローダーにある Bukkit API のクラスローダーからリソースだけを読む。
        val loaders = listOfNotNull(
            org.bukkit.Bukkit::class.java.classLoader,
            Thread.currentThread().contextClassLoader,
            ClassLoader.getSystemClassLoader(),
            CaveTrimPack::class.java.classLoader,
        )
        for (loader in loaders) {
            loader.getResourceAsStream(path)?.use { return it.readBytes().decodeToString() }
        }
        return null
    }
}
