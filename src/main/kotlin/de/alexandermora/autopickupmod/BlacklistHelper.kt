package de.alexandermora.autopickupmod

import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.Identifier
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import java.util.Locale

object BlacklistHelper {

    fun rebuildCache() {
        rebuildCacheFromList(ModConfig.BLACKLISTED_ITEMS.get())
        rebuildWhitelistFromList(ModConfig.WHITELISTED_ITEMS.get())
    }

    internal fun rebuildCacheFromList(configured: List<String?>?) {
        ModConfig.cacheBlacklist = resolve(configured, "blacklisted")
        ServerAutoPickupMod.LOGGER.info("Blacklist cache rebuilt with {} item(s)", ModConfig.cacheBlacklist.size)
    }

    internal fun rebuildWhitelistFromList(configured: List<String?>?) {
        ModConfig.cacheWhitelist = resolve(configured, "whitelisted")
        ServerAutoPickupMod.LOGGER.info("Whitelist cache rebuilt with {} item(s)", ModConfig.cacheWhitelist.size)
    }

    private fun resolve(configured: List<String?>?, label: String): Set<Item> {
        val resolved = mutableSetOf<Item>()

        for (raw in configured.orEmpty()) {
            if (raw == null || raw.isBlank()) {
                continue
            }

            val normalized = raw.trim().lowercase(Locale.ROOT)

            val id = runCatching { Identifier.parse(normalized) }.getOrNull()
            if (id == null) {
                ServerAutoPickupMod.LOGGER.warn("Invalid {} item id: {}", label, raw)
                continue
            }

            if (!BuiltInRegistries.ITEM.containsKey(id)) {
                ServerAutoPickupMod.LOGGER.warn("Unknown {} item id: {}", label, raw)
                continue
            }

            resolved.add(BuiltInRegistries.ITEM.getValue(id))
        }

        return resolved.toSet()
    }

    /** Blacklist always wins; an empty whitelist allows everything. */
    fun isAllowed(stack: ItemStack): Boolean {
        if (stack.isEmpty || isBlacklisted(stack.item)) return false
        val whitelist = ModConfig.cacheWhitelist
        return whitelist.isEmpty() || whitelist.contains(stack.item)
    }

    fun isBlacklisted(stack: ItemStack): Boolean {
        return !stack.isEmpty && isBlacklisted(stack.item)
    }

    internal fun isBlacklisted(item: Item): Boolean {
        return ModConfig.cacheBlacklist.contains(item)
    }
}