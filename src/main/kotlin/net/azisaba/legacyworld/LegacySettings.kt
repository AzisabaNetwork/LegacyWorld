package net.azisaba.legacyworld

import org.bukkit.configuration.file.FileConfiguration

data class LegacySettings(
    val carvers: Boolean,
    val decorations: Boolean,
    val structures: Boolean,
    val blockedStructures: Set<String>,
) {
    companion object {
        fun load(config: FileConfiguration): LegacySettings = LegacySettings(
            carvers = config.getBoolean("carvers", true),
            decorations = config.getBoolean("vanilla-decorations", true),
            structures = config.getBoolean("vanilla-structures", true),
            blockedStructures = config.getStringList("blocked-structures").map { if (':' in it) it else "minecraft:$it" }.toSet(),
        )
    }
}
