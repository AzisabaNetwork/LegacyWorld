package net.azisaba.legacyworld

import io.papermc.paper.command.brigadier.BasicCommand
import io.papermc.paper.command.brigadier.CommandSourceStack
import io.papermc.paper.plugin.lifecycle.event.types.LifecycleEvents
import io.papermc.paper.registry.RegistryAccess
import io.papermc.paper.registry.RegistryKey
import org.bukkit.Bukkit
import org.bukkit.World
import org.bukkit.WorldCreator
import org.bukkit.WorldType
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.world.AsyncStructureSpawnEvent
import org.bukkit.event.world.WorldInitEvent
import org.bukkit.generator.ChunkGenerator
import org.bukkit.plugin.java.JavaPlugin
import net.azisaba.legacyworld.trim.GeodeRemover
import net.azisaba.legacyworld.trim.TrimmedWorlds

class LegacyWorld : JavaPlugin(), Listener {
    private lateinit var settings: LegacySettings

    override fun onLoad() {
        // bukkit.yml の generator 指定はワールド読み込み前に解決されるので onLoad で設定を読む
        saveDefaultConfig()
        settings = LegacySettings.load(config)
    }

    override fun onEnable() {
        server.pluginManager.registerEvents(this, this)
        server.worlds.forEach(::setupWorld)
        lifecycleManager.registerEventHandler(LifecycleEvents.COMMANDS) { event ->
            event.registrar().register("legacyworld", "洞窟除去ワールドを作成", CreateCommand())
        }
    }

    override fun getDefaultWorldGenerator(worldName: String, id: String?): ChunkGenerator = LegacyChunkGenerator(settings)

    @EventHandler
    fun onWorldInit(event: WorldInitEvent) = setupWorld(event.world)

    /** 洞窟除去ワールドなら、チャンク生成時の追加処理(アメジストジオードの除去)を付ける */
    private fun setupWorld(world: World) {
        if (!config.getBoolean("trim-caves.remove-amethyst-geodes", true)) return
        if (GeodeRemover in world.populators || !TrimmedWorlds.isTrimmed(world)) return
        world.populators.add(GeodeRemover)
        logger.info("${world.name}: 洞窟除去ワールドとして、アメジストジオードを生成しないようにしました")
    }

    /** Y<0 に置かれる構造物(トライアルチャンバー等)を、Y<0 の無いワールドでは止める */
    @EventHandler
    fun onStructure(event: AsyncStructureSpawnEvent) {
        val world = event.world
        val noNegativeY = world.environment == World.Environment.NORMAL && world.minHeight >= 0
        if (world.generator !is LegacyChunkGenerator && !noNegativeY) return
        val key = RegistryAccess.registryAccess().getRegistry(RegistryKey.STRUCTURE).getKey(event.structure) ?: return
        if (key.toString() in settings.blockedStructures) event.isCancelled = true
    }

    private inner class CreateCommand : BasicCommand {
        override fun execute(source: CommandSourceStack, args: Array<out String>) {
            val sender = source.sender
            if (args.size !in 2..3 || args[0] != "create") {
                sender.sendRichMessage("<red>/legacyworld create <ワールド名> [シード]")
                return
            }
            if (!config.getBoolean("trim-caves.enabled", true)) {
                sender.sendRichMessage("<red>trim-caves.enabled が false のため作成できません。")
                return
            }
            val name = args[1]
            Bukkit.getWorld(name)?.let {
                sender.sendRichMessage("<yellow>ワールド $name は既に読み込まれています。")
                return
            }
            val type = WorldType.valueOf(LegacyWorldBootstrap.trimWorldType(config).uppercase())
            val creator = WorldCreator(name).environment(World.Environment.NORMAL).type(type)
            args.getOrNull(2)?.let { s -> creator.seed(s.toLongOrNull() ?: s.hashCode().toLong()) }
            sender.sendRichMessage("<gray>洞窟除去ワールド $name を生成中...")
            val world = creator.createWorld()
            sender.sendRichMessage(
                if (world != null) "<green>ワールド $name を作成しました (seed: ${world.seed}, Y=${world.minHeight}..${world.maxHeight - 1})"
                else "<red>作成に失敗しました",
            )
        }

        override fun permission() = "legacyworld.admin"
    }
}
