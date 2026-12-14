package de.alexandermora.autopickupmod

import net.minecraft.core.BlockPos
import net.minecraft.core.Registry
import net.minecraft.core.registries.Registries
import net.minecraft.gametest.framework.FunctionGameTestInstance
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.gametest.framework.TestData
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.ExperienceOrb
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.GameType
import net.minecraft.world.phys.AABB
import net.minecraft.world.level.block.Blocks
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.event.RegisterGameTestsEvent
import net.neoforged.neoforge.event.level.BlockDropsEvent
import net.neoforged.neoforge.event.tick.PlayerTickEvent
import net.neoforged.neoforge.registries.RegisterEvent
import java.util.function.Consumer

/**
 * In-game tests against real inventories, real events and a real server. They run with `gradlew runGameTestServer`
 * (the test source set is part of the mod for the run configurations), never in the shipped jar.
 */
@EventBusSubscriber(modid = ServerAutoPickupMod.MODID)
object AutoPickupGameTests {

    private val tests: Map<String, Consumer<GameTestHelper>> = linkedMapOf(
        "direct_partial_insert_conserves_items" to Consumer { directPartialInsert(it) },
        "direct_full_inventory_keeps_drop" to Consumer { directFullInventory(it) },
        "direct_skips_creative_players" to Consumer { directSkipsCreative(it) },
        "direct_block_break_by_player_goes_to_inventory" to Consumer { directBlockBreakByPlayer(it) },
        "direct_block_break_without_player_spawns_item" to Consumer { directBlockBreakWithoutPlayer(it) },
        "magnet_partial_pickup_conserves_items" to Consumer { magnetPartial(it) },
        "hybrid_does_not_collect_twice" to Consumer { hybridNoDoubleCollection(it) },
        "config_refresh_reads_the_loaded_spec" to Consumer { configRefresh(it) },
        "direct_block_experience_repairs_mending_then_gives_the_rest" to Consumer { directExperienceMending(it) },
        "direct_block_experience_is_untouched_when_disabled" to Consumer { directExperienceDisabled(it) },
        "magnet_collects_experience_orbs" to Consumer { magnetOrbs(it) },
        "command_toggles_the_player_preference" to Consumer { commandToggle(it) },
    )

    private var testsRegistered = false

    private fun id(name: String) = Identifier.fromNamespaceAndPath(ServerAutoPickupMod.MODID, name)

    @SubscribeEvent
    @JvmStatic
    fun registerFunctions(event: RegisterEvent) {
        if (event.registryKey != Registries.TEST_FUNCTION) return
        // The registry is filled more than once during startup, so register each function only once.
        @Suppress("UNCHECKED_CAST")
        val registry = event.registry as? Registry<Consumer<GameTestHelper>> ?: return
        tests.forEach { (name, function) ->
            if (!registry.containsKey(id(name))) Registry.register(registry, id(name), function)
        }
    }

    @SubscribeEvent
    @JvmStatic
    fun registerTests(event: RegisterGameTestsEvent) {
        // Fired more than once into the same registries during startup; duplicate keys are an error.
        if (testsRegistered) return
        testsRegistered = true
        val environment = event.registerEnvironment(id("default"))
        tests.keys.forEach { name ->
            event.registerTest(
                id(name),
                FunctionGameTestInstance(
                    ResourceKey.create(Registries.TEST_FUNCTION, id(name)),
                    TestData(environment, Identifier.withDefaultNamespace("empty"), 100, 0, true),
                ),
            )
        }
    }

    // --- scenarios ---

    private fun directPartialInsert(helper: GameTestHelper) {
        withMode(PickupMode.DIRECT) {
            val player = survivalPlayer(helper)
            fillWith(player, Items.DIRT, except = 0 to ItemStack(Items.STONE, 60))
            val drop = dropAt(helper, ItemStack(Items.STONE, 10))
            val drops = mutableListOf(drop)

            DirectPickupEvents.collect(player, drops)

            val inInventory = count(player, Items.STONE)
            val remaining = drops.sumOf { it.item.count }
            check(helper, inInventory + remaining == 70, "stone not conserved: inventory=$inInventory remaining=$remaining")
            check(helper, inInventory == 64 && remaining == 6, "expected 64 in inventory and 6 left, got $inInventory/$remaining")
        }
        helper.succeed()
    }

    private fun directFullInventory(helper: GameTestHelper) {
        withMode(PickupMode.DIRECT) {
            val player = survivalPlayer(helper)
            fillWith(player, Items.DIRT)
            val drops = mutableListOf(dropAt(helper, ItemStack(Items.STONE, 10)))

            DirectPickupEvents.collect(player, drops)

            check(helper, drops.size == 1 && drops[0].item.count == 10, "drop must be untouched")
            check(helper, count(player, Items.STONE) == 0, "nothing may be inserted")
        }
        helper.succeed()
    }

    private fun directSkipsCreative(helper: GameTestHelper) {
        withMode(PickupMode.DIRECT) {
            val player = survivalPlayer(helper)
            player.setGameMode(GameType.CREATIVE)
            val drops = mutableListOf(dropAt(helper, ItemStack(Items.STONE, 10)))

            DirectPickupEvents.collect(player, drops)

            check(helper, drops.size == 1 && drops[0].item.count == 10, "creative loot must still spawn")
        }
        helper.succeed()
    }

    private fun directBlockBreakByPlayer(helper: GameTestHelper) {
        withMode(PickupMode.DIRECT) {
            val player = survivalPlayer(helper)
            val pos = BlockPos(0, 0, 0)
            helper.setBlock(pos, Blocks.SAND)

            val destroyed = player.gameMode.destroyBlock(helper.absolutePos(pos))
            val nearby = helper.level.getEntitiesOfClass(ItemEntity::class.java, AABB(helper.absolutePos(pos)).inflate(3.0)).size

            check(helper, count(player, Items.SAND) == 1, "sand should be in the inventory (destroyed=$destroyed, mode=${player.gameMode.gameModeForPlayer}, spawned=$nearby, alive=${player.isAlive})")
            check(helper, helper.level.getEntitiesOfClass(ItemEntity::class.java, AABB(helper.absolutePos(BlockPos(0, 0, 0))).inflate(3.0)).isEmpty(), "no item entity may spawn")
        }
        helper.succeed()
    }

    private fun directBlockBreakWithoutPlayer(helper: GameTestHelper) {
        withMode(PickupMode.DIRECT) {
            val player = survivalPlayer(helper)
            val pos = BlockPos(0, 0, 0)
            helper.setBlock(pos, Blocks.SAND)

            helper.level.destroyBlock(helper.absolutePos(pos), true) // no breaker: dispenser, piston, farm...

            check(helper, count(player, Items.SAND) == 0, "unattributed drops must not enter an inventory")
            check(
                helper,
                helper.level.getEntitiesOfClass(ItemEntity::class.java, AABB(helper.absolutePos(BlockPos(0, 0, 0))).inflate(3.0)).size == 1,
                "the drop must spawn normally",
            )
        }
        helper.succeed()
    }

    private fun magnetPartial(helper: GameTestHelper) {
        val previousInterval = ModConfig.cachedScanInterval
        ModConfig.cachedScanInterval = 1
        try {
            withMode(PickupMode.MAGNET) {
                val player = survivalPlayer(helper)
                fillWith(player, Items.DIRT, except = 0 to ItemStack(Items.STONE, 60))
                val drop = dropAt(helper, ItemStack(Items.STONE, 10)).also { it.setNoPickUpDelay() }

                PickupEvents.onPlayerTick(PlayerTickEvent.Post(player))

                val inInventory = count(player, Items.STONE)
                val remaining = if (drop.isRemoved) 0 else drop.item.count
                check(helper, inInventory + remaining == 70, "stone not conserved: inventory=$inInventory remaining=$remaining")
                check(helper, inInventory == 64 && remaining == 6 && !drop.isRemoved, "expected 64 in inventory and 6 left in the world, got $inInventory/$remaining")
            }
        } finally {
            ModConfig.cachedScanInterval = previousInterval
        }
        helper.succeed()
    }

    private fun hybridNoDoubleCollection(helper: GameTestHelper) {
        val previousInterval = ModConfig.cachedScanInterval
        ModConfig.cachedScanInterval = 1
        try {
            withMode(PickupMode.HYBRID) {
                val player = survivalPlayer(helper)
                val pos = BlockPos(0, 0, 0)
                helper.setBlock(pos, Blocks.SAND)

                player.gameMode.destroyBlock(helper.absolutePos(pos))
                PickupEvents.onPlayerTick(PlayerTickEvent.Post(player))
                PickupEvents.onPlayerTick(PlayerTickEvent.Post(player))

                val around = AABB(helper.absolutePos(pos)).inflate(3.0)
                check(helper, count(player, Items.SAND) == 1, "exactly one sand expected, got ${count(player, Items.SAND)}")
                check(helper, helper.level.getEntitiesOfClass(ItemEntity::class.java, around).isEmpty(), "no leftover item entity")
            }
        } finally {
            ModConfig.cachedScanInterval = previousInterval
        }
        helper.succeed()
    }

    private fun configRefresh(helper: GameTestHelper) {
        val before = listOf(ModConfig.cachedMode, ModConfig.cachedScanInterval, ModConfig.cachedMaxItemsPerScan, ModConfig.cachedRequireLineOfSight)
        ModConfig.cachedMode = PickupMode.HYBRID
        ModConfig.cachedScanInterval = 99
        ModConfig.cachedMaxItemsPerScan = 1
        ModConfig.cachedRequireLineOfSight = true
        try {
            ConfigEvents.refreshCaches(ModConfig.SPEC, "test")

            check(helper, ModConfig.cachedMode == ModConfig.MODE.get(), "mode not refreshed")
            check(helper, ModConfig.cachedScanInterval == ModConfig.SCAN_INTERVAL_TICKS.get(), "interval not refreshed")
            check(helper, ModConfig.cachedMaxItemsPerScan == ModConfig.MAX_ITEMS_PER_SCAN.get(), "budget not refreshed")
            check(helper, ModConfig.cachedRequireLineOfSight == ModConfig.REQUIRE_LINE_OF_SIGHT.get(), "line of sight not refreshed")
            check(helper, ModConfig.cachedPickupRange == ModConfig.PICKUP_RANGE.get(), "range not refreshed")
        } finally {
            ModConfig.cachedMode = before[0] as PickupMode
            ModConfig.cachedScanInterval = before[1] as Int
            ModConfig.cachedMaxItemsPerScan = before[2] as Int
            ModConfig.cachedRequireLineOfSight = before[3] as Boolean
        }
        helper.succeed()
    }

    private fun blockDrops(helper: GameTestHelper, player: ServerPlayer, experience: Int): BlockDropsEvent {
        val event = BlockDropsEvent(
            helper.level, helper.absolutePos(BlockPos(0, 0, 0)), Blocks.SAND.defaultBlockState(), null, mutableListOf(), player, ItemStack.EMPTY,
        )
        event.droppedExperience = experience
        return event
    }

    private fun directExperienceMending(helper: GameTestHelper) {
        val previous = ModConfig.cachedDirectBlockExperience
        ModConfig.cachedDirectBlockExperience = true
        try {
            withMode(PickupMode.DIRECT) {
                val player = survivalPlayer(helper)
                val mending = helper.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.MENDING)
                val pick = ItemStack(Items.DIAMOND_PICKAXE)
                pick.enchant(mending, 1)
                pick.damageValue = 500
                player.setItemSlot(EquipmentSlot.MAINHAND, pick)
                val event = blockDrops(helper, player, 10)

                DirectPickupEvents.onBlockDrops(event)

                check(helper, event.droppedExperience == 0, "the event experience must be consumed, got ${event.droppedExperience}")
                check(helper, pick.damageValue < 500, "Mending must repair the pickaxe, damage=${pick.damageValue}")
                // 10 xp * repair ratio 2 = 20 durability needs all 10 xp, so nothing is left for the player.
                check(helper, pick.damageValue == 480 && player.totalExperience == 0, "damage=${pick.damageValue} xp=${player.totalExperience}")
            }
        } finally {
            ModConfig.cachedDirectBlockExperience = previous
        }
        helper.succeed()
    }

    private fun directExperienceDisabled(helper: GameTestHelper) {
        // Pin the precondition: the run config on a developer machine may have the option switched on.
        val previous = ModConfig.cachedDirectBlockExperience
        ModConfig.cachedDirectBlockExperience = false
        try {
            withMode(PickupMode.DIRECT) {
                val player = survivalPlayer(helper)
                val event = blockDrops(helper, player, 10)

                DirectPickupEvents.onBlockDrops(event)

                check(helper, event.droppedExperience == 10 && player.totalExperience == 0, "experience must stay with the world when the option is off")
            }
        } finally {
            ModConfig.cachedDirectBlockExperience = previous
        }
        helper.succeed()
    }

    private fun magnetOrbs(helper: GameTestHelper) {
        val previousInterval = ModConfig.cachedScanInterval
        val previousOrbs = ModConfig.cachedMagnetExperience
        ModConfig.cachedScanInterval = 1
        ModConfig.cachedMagnetExperience = true
        try {
            withMode(PickupMode.MAGNET) {
                val player = survivalPlayer(helper)
                val orb = ExperienceOrb(helper.level, player.x, player.y, player.z, 7)
                helper.level.addFreshEntity(orb)

                PickupEvents.onPlayerTick(PlayerTickEvent.Post(player))

                check(helper, orb.isRemoved && player.totalExperience == 7, "removed=${orb.isRemoved} xp=${player.totalExperience}")
            }
        } finally {
            ModConfig.cachedScanInterval = previousInterval
            ModConfig.cachedMagnetExperience = previousOrbs
        }
        helper.succeed()
    }

    private fun commandToggle(helper: GameTestHelper) {
        val player = survivalPlayer(helper)
        val commands = helper.level.server.commands
        try {
            commands.performPrefixedCommand(player.createCommandSourceStack(), "autopickup off")
            check(helper, !PlayerPreferences.current.isEnabled(player.uuid), "player must be opted out after /autopickup off")
            check(helper, !PickupService.isEligible(player), "an opted-out player must not be eligible")

            commands.performPrefixedCommand(player.createCommandSourceStack(), "autopickup toggle")
            check(helper, PlayerPreferences.current.isEnabled(player.uuid), "toggle must switch back on")
            check(helper, PickupService.isEligible(player), "the player must be eligible again")
        } finally {
            PlayerPreferences.current.setEnabled(player.uuid, true)
        }
        helper.succeed()
    }

    // --- helpers ---

    /** The default config blacklists dirt, so block tests use sand. The mock player defaults to creative, which DIRECT deliberately skips. */
    private fun survivalPlayer(helper: GameTestHelper): ServerPlayer =
        helper.makeMockServerPlayerInLevel().also {
            it.setGameMode(GameType.SURVIVAL)
            val at = helper.absoluteVec(net.minecraft.world.phys.Vec3(1.5, 1.0, 1.5))
            it.setPos(at.x, at.y, at.z) // inside the test area, next to the drops
        }

    private fun withMode(mode: PickupMode, body: () -> Unit) {
        val previous = ModConfig.cachedMode
        ModConfig.cachedMode = mode
        try {
            body()
        } finally {
            ModConfig.cachedMode = previous
        }
    }

    private fun check(helper: GameTestHelper, condition: Boolean, message: String) =
        helper.assertTrue(condition, Component.literal(message))

    /** Fills every main slot with a full stack of [item]; [except] overrides one slot. */
    private fun fillWith(player: ServerPlayer, item: net.minecraft.world.item.Item, except: Pair<Int, ItemStack>? = null) {
        for (slot in 0 until player.inventory.containerSize) {
            player.inventory.setItem(slot, ItemStack(item, item.getDefaultMaxStackSize()))
        }
        except?.let { player.inventory.setItem(it.first, it.second) }
    }

    private fun count(player: ServerPlayer, item: net.minecraft.world.item.Item): Int {
        var total = 0
        for (slot in 0 until player.inventory.containerSize) {
            val stack = player.inventory.getItem(slot)
            if (stack.`is`(item)) total += stack.count
        }
        return total
    }

    private fun dropAt(helper: GameTestHelper, stack: ItemStack): ItemEntity {
        val pos = helper.absoluteVec(net.minecraft.world.phys.Vec3(1.5, 1.0, 1.5))
        val entity = ItemEntity(helper.level, pos.x, pos.y, pos.z, stack)
        helper.level.addFreshEntity(entity)
        return entity
    }
}
