package de.alexandermora.autopickupmod

import net.minecraft.world.item.Item
import net.neoforged.neoforge.common.ModConfigSpec

object ModConfig {
    @JvmField
    val SPEC: ModConfigSpec

    @JvmField
    val ENABLED: ModConfigSpec.BooleanValue

    @JvmField
    val ALLOW_PLAYER_TOGGLE: ModConfigSpec.BooleanValue

    @JvmField
    val MODE: ModConfigSpec.EnumValue<PickupMode>

    @JvmField
    val PICKUP_RANGE: ModConfigSpec.DoubleValue

    @JvmField
    val SCAN_INTERVAL_TICKS: ModConfigSpec.IntValue

    @JvmField
    val REQUIRE_LINE_OF_SIGHT: ModConfigSpec.BooleanValue

    @JvmField
    val MAX_ITEMS_PER_SCAN: ModConfigSpec.IntValue

    @JvmField
    val PLAYER_DROP_PROTECTION_TICKS: ModConfigSpec.IntValue

    @JvmField
    val MAGNET_EXPERIENCE_ORBS: ModConfigSpec.BooleanValue

    @JvmField
    val DIRECT_BLOCK_EXPERIENCE: ModConfigSpec.BooleanValue

    @JvmField
    val DIRECT_MOB_EXPERIENCE: ModConfigSpec.BooleanValue

    @JvmField
    val WHITELISTED_ITEMS: ModConfigSpec.ConfigValue<List<String>>

    @JvmField
    val BLACKLISTED_ITEMS: ModConfigSpec.ConfigValue<List<String>>

    @Volatile
    @JvmField
    var cachedEnabled: Boolean = true

    @Volatile
    @JvmField
    var cachedAllowPlayerToggle: Boolean = true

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
    var cachedRequireLineOfSight: Boolean = false

    @Volatile
    @JvmField
    var cachedProtectionTicks: Int = 100

    @Volatile
    @JvmField
    var cachedMagnetExperience: Boolean = false

    @Volatile
    @JvmField
    var cachedDirectBlockExperience: Boolean = false

    @Volatile
    @JvmField
    var cachedDirectMobExperience: Boolean = false

    @Volatile
    @JvmField
    var cacheWhitelist: Set<Item> = setOf()

    @Volatile
    @JvmField
    var cacheBlacklist: Set<Item> = setOf()

    init {
        val builder = ModConfigSpec.Builder()

        builder.push("general")

        ENABLED = builder
            .comment("Master switch for the whole mod.")
            .define("enabled", true)

        ALLOW_PLAYER_TOGGLE = builder
            .comment("Let players switch their own auto pickup off with /autopickup. If false, everyone follows the server.")
            .define("allow_player_toggle", true)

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

        REQUIRE_LINE_OF_SIGHT = builder
            .comment("MAGNET only: skip items the player cannot see (behind walls). Costs one ray cast per item.")
            .define("require_line_of_sight", false)

        PLAYER_DROP_PROTECTION_TICKS = builder
            .comment(
                "MAGNET only: items thrown by a player (including a dying player's drops) are not auto-picked up",
                "until they are this many ticks old. 0 disables. Vanilla pickup by walking over them is unaffected."
            )
            .defineInRange("player_drop_protection_ticks", 100, 0, 12000)

        MAGNET_EXPERIENCE_ORBS = builder
            .comment("MAGNET only: also pull nearby experience orbs in (vanilla pickup, so Mending applies).")
            .define("collect_experience_orbs", false)

        DIRECT_BLOCK_EXPERIENCE = builder
            .comment("DIRECT only: give the experience of blocks the player breaks straight to the player (Mending applies).")
            .define("direct_block_experience", false)

        DIRECT_MOB_EXPERIENCE = builder
            .comment("DIRECT only: give the experience of mobs the player kills straight to the player (Mending applies).")
            .define("direct_mob_experience", false)

        WHITELISTED_ITEMS = builder
            .comment(
                "If not empty, only these items are auto-picked up. The blacklist always wins over the whitelist."
            )
            .defineListAllowEmpty(
                "whitelisted_items",
                listOf<String>(),
                { it is String && it.contains(":") }
            )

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