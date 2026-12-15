package de.alexandermora.autopickupmod

import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.config.IConfigSpec
import net.neoforged.fml.event.config.ModConfigEvent

object ConfigEvents {

    @SubscribeEvent
    fun onConfigLoading(event: ModConfigEvent.Loading) {
        refreshCaches(event.config.spec, "loaded")
    }

    @SubscribeEvent
    fun onConfigReloading(event: ModConfigEvent.Reloading) {
        refreshCaches(event.config.spec, "reloaded")
    }

    internal fun refreshCaches(spec: IConfigSpec, action: String) {
        if (spec !== ModConfig.SPEC) {
            return
        }

        ModConfig.cachedEnabled = ModConfig.ENABLED.get()
        ModConfig.cachedAllowPlayerToggle = ModConfig.ALLOW_PLAYER_TOGGLE.get()
        ModConfig.cachedMode = ModConfig.MODE.get()
        ModConfig.cachedPickupRange = ModConfig.PICKUP_RANGE.get()
        ModConfig.cachedScanInterval = ModConfig.SCAN_INTERVAL_TICKS.get()
        ModConfig.cachedMaxItemsPerScan = ModConfig.MAX_ITEMS_PER_SCAN.get()
        ModConfig.cachedRequireLineOfSight = ModConfig.REQUIRE_LINE_OF_SIGHT.get()
        ModConfig.cachedProtectionTicks = ModConfig.PLAYER_DROP_PROTECTION_TICKS.get()
        ModConfig.cachedMagnetExperience = ModConfig.MAGNET_EXPERIENCE_ORBS.get()
        ModConfig.cachedDirectBlockExperience = ModConfig.DIRECT_BLOCK_EXPERIENCE.get()
        ModConfig.cachedDirectMobExperience = ModConfig.DIRECT_MOB_EXPERIENCE.get()
        BlacklistHelper.rebuildCache()

        ServerAutoPickupMod.LOGGER.info("Pickup range {}: {} and blacklist: OK", action, ModConfig.cachedPickupRange)
    }
}