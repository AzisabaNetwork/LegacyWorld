package net.azisaba.legacyworld

import io.papermc.paper.plugin.bootstrap.BootstrapContext
import io.papermc.paper.plugin.bootstrap.PluginBootstrap
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents
import net.azisaba.legacyworld.trim.CaveTrimPack
import net.azisaba.legacyworld.trim.LevelDatCleanup
import net.kyori.adventure.text.Component
import org.bukkit.configuration.file.YamlConfiguration
import java.nio.file.Files
import java.nio.file.Path
import java.util.logging.Logger

/**
 * ワールド生成のデータパックはサーバー起動前にしか登録できないため、ブートストラップで登録する。
 */
class LegacyWorldBootstrap : PluginBootstrap {
    override fun bootstrap(context: BootstrapContext) {
        val logger = Logger.getLogger("LegacyWorld")
        // 旧方式(独自ディメンション legacyworld:<名前>)で起動した際に各ワールドの level.dat へ書き込まれた
        // ディメンション定義を消す。ワールド読み込み前に行う必要がある。一度きりの後始末なので、済んだら印を残して二度と走らせない
        val cleanupMarker = context.dataDirectory.resolve(".legacy-dimension-cleanup-done")
        if (!Files.exists(cleanupMarker)) {
            LevelDatCleanup.run(worldContainer(), logger)
            Files.createDirectories(context.dataDirectory)
            Files.writeString(cleanupMarker, "旧ディメンション定義の後始末は完了しています。再実行したい場合はこのファイルを削除してください。\n")
        }
        val configFile = context.dataDirectory.resolve("config.yml")
        val config = if (Files.exists(configFile)) YamlConfiguration.loadConfiguration(configFile.toFile()) else YamlConfiguration()
        if (!config.getBoolean("trim-caves.enabled", true)) {
            logger.info("trim-caves.enabled: false のため、洞窟除去データパックは登録しません")
            return
        }
        val options = CaveTrimPack.Options(
            presetSlot = trimWorldType(config),
            disableOreVeins = config.getBoolean("trim-caves.disable-ore-veins", false),
            removeBelowZero = config.getBoolean("trim-caves.remove-below-zero", true),
        )
        val pack = CaveTrimPack.write(context.dataDirectory.resolve("generated-datapack"), options, logger) ?: return

        context.lifecycleManager.registerEventHandler(LifecycleEvents.DATAPACK_DISCOVERY) { event ->
            event.registrar().discoverPack(pack, "cave_trim") {
                it.title(Component.text("LegacyWorld 洞窟除去")).autoEnableOnServerStart(true)
            }
            logger.info("ワールドタイプ ${options.presetSlot.uppercase()} を洞窟除去ワールドに差し替えました")
        }
    }

    /** bukkit.yml の settings.world-container (未指定ならサーバーのルート) */
    private fun worldContainer(): Path {
        val bukkitYml = Path.of("bukkit.yml")
        val configured = if (Files.exists(bukkitYml)) YamlConfiguration.loadConfiguration(bukkitYml.toFile()).getString("settings.world-container") else null
        return Path.of(configured?.takeIf { it.isNotBlank() } ?: ".")
    }

    companion object {
        fun trimWorldType(config: org.bukkit.configuration.Configuration): String =
            config.getString("trim-caves.world-type", "amplified")!!.lowercase()
    }
}
