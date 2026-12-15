package de.alexandermora.autopickupmod

import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.ModContainer
import net.neoforged.fml.common.Mod
import net.neoforged.fml.config.ModConfig.Type
import net.neoforged.fml.loading.FMLPaths
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.nio.file.Files

/** Mod entry point: creates the config folder and registers the server config spec. */
@Mod(ServerAutoPickupMod.MODID)
class ServerAutoPickupMod(modBus: IEventBus, modContainer: ModContainer) {

    companion object {
        const val MODID = "autopickupmod"
        val LOGGER: Logger = LoggerFactory.getLogger(MODID)

        /**
         * The config type loaded on both sides from the global config folder and never synced to clients
         * (COMMON before FML 12, LOCAL since). Chosen by name: the enum order is not a contract, and SYNCED would push
         * the config to clients that do not have this server-side mod.
         */
        fun configType(): Type? = pick(Type.entries, Type::name)

        /** Picks the first entry named LOCAL or COMMON; split out so the choice can be tested with any enum order. */
        internal fun <T> pick(entries: Iterable<T>, name: (T) -> String): T? =
            entries.firstOrNull { name(it) == "LOCAL" || name(it) == "COMMON" }
    }

    init {
        val folder = FMLPaths.CONFIGDIR.get().resolve("autopickup")

        runCatching { Files.createDirectories(folder) }
            .onFailure { e -> LOGGER.warn("Could not create config folder: {}", folder, e) }

        val configType = configType()
        if (configType != null) {
            modContainer.registerConfig(configType, ModConfig.SPEC, "autopickup/autopickup-server.toml")
        } else {
            LOGGER.error("Failed to find appropriate config type for registration")
        }
        modBus.register(ConfigEvents)
    }
}