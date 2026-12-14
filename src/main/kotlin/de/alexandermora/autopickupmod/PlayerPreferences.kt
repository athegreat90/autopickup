package de.alexandermora.autopickupmod

import com.mojang.serialization.Codec
import net.minecraft.core.UUIDUtil
import net.minecraft.resources.Identifier
import net.minecraft.server.MinecraftServer
import net.minecraft.world.level.saveddata.SavedData
import net.minecraft.world.level.saveddata.SavedDataType
import java.util.UUID
import java.util.function.Supplier

/**
 * Players who switched automatic pickup off, persisted in the world's data storage (`data/autopickupmod_...`).
 * Only opt-outs are stored: everyone else follows the server defaults, so the file stays tiny. Accessed on the
 * server thread only (commands and ticks).
 */
class PlayerPreferences(private val disabled: MutableSet<UUID> = HashSet()) : SavedData() {

    fun isEnabled(player: UUID?): Boolean = !disabled.contains(player)

    fun setEnabled(player: UUID, enabled: Boolean) {
        val changed = if (enabled) disabled.remove(player) else disabled.add(player)
        if (changed) setDirty()
    }

    companion object {
        val CODEC: Codec<PlayerPreferences> = UUIDUtil.CODEC.listOf().xmap(
            { PlayerPreferences(it.toMutableSet()) },
            { it.disabled.toList() },
        )

        val TYPE: SavedDataType<PlayerPreferences> = SavedDataType(
            Identifier.fromNamespaceAndPath(ServerAutoPickupMod.MODID, "player_preferences"),
            Supplier { PlayerPreferences() },
            CODEC,
        )

        /** Loaded when the server starts so the tick path never touches the data storage. */
        @Volatile
        var current: PlayerPreferences = PlayerPreferences()
            private set

        fun load(server: MinecraftServer) {
            current = server.overworld().dataStorage.computeIfAbsent(TYPE)
        }

        fun unload() {
            current = PlayerPreferences()
        }

        /** Server defaults decide when players may not toggle; otherwise the player's own choice applies. */
        fun isEnabledFor(player: UUID?): Boolean = !ModConfig.cachedAllowPlayerToggle || current.isEnabled(player)
    }
}
