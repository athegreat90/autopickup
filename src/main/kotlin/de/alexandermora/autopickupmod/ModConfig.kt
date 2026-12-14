package de.alexandermora.autopickupmod

import net.minecraft.world.item.Item
import net.neoforged.neoforge.common.ModConfigSpec

object ModConfig {
    @JvmField
    val SPEC: ModConfigSpec

    @JvmField
    val MODE: ModConfigSpec.EnumValue<PickupMode>

    @JvmField
    val PICKUP_RANGE: ModConfigSpec.DoubleValue

    @JvmField
    val SCAN_INTERVAL_TICKS: ModConfigSpec.IntValue

    @JvmField
    val MAX_ITEMS_PER_SCAN: ModConfigSpec.IntValue

    @JvmField
    val BLACKLISTED_ITEMS: ModConfigSpec.ConfigValue<List<String>>

    @Volatile
    @JvmField
    var cachedMode: PickupMode = PickupMode.MAGNET

    @Volatile
    @JvmField
    var cachedPickupRange: Double = 5.0

    @Volatile
    @JvmField
    var cachedScanInterval: Int = 5

    @Volatile
    @JvmField
    var cachedMaxItemsPerScan: Int = 64

    @Volatile
    @JvmField
    var cacheBlacklist: Set<Item> = setOf()

    init {
        val builder = ModConfigSpec.Builder()

        builder.push("general")

        MODE = builder
            .comment(
                "MAGNET: pull nearby dropped items in (needs scanning). DIRECT: put drops caused by the player straight",
                "into the inventory, no scanning. HYBRID: both."
            )
            .defineEnum("mode", PickupMode.MAGNET)

        PICKUP_RANGE = builder
            .comment("How far from the player items can be auto-picked up.")
            .defineInRange("pickup_range", 5.0, 0.5, 16.0)

        SCAN_INTERVAL_TICKS = builder
            .comment("Ticks between pickup scans per player (20 ticks = 1 second). Higher is cheaper, 1 scans every tick.")
            .defineInRange("scan_interval_ticks", 5, 1, 100)

        MAX_ITEMS_PER_SCAN = builder
            .comment("Maximum item entities handled per scan; the rest wait for the next scan.")
            .defineInRange("max_items_per_scan", 64, 1, 1024)

        BLACKLISTED_ITEMS = builder
            .comment("Items that should never be auto-picked up.")
            .defineListAllowEmpty(
                "blacklisted_items",
                listOf("minecraft:dirt"),
                { it is String && it.contains(":") }
            )

        builder.pop()

        SPEC = builder.build()
    }
}