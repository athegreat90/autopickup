package de.alexandermora.autopickupmod

import net.minecraft.SharedConstants
import net.minecraft.core.BlockPos
import net.minecraft.server.Bootstrap
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.LivingEntity
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent
import net.neoforged.neoforge.event.level.BlockDropsEvent
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.mock
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when` as whenever

@Tag("minecraft")
class DirectPickupEventsTest {

    companion object {
        @JvmStatic
        @BeforeAll
        fun bootstrapMinecraft() {
            SharedConstants.tryDetectVersion()
            Bootstrap.bootStrap()
        }
    }

    @AfterEach
    fun reset() {
        ModConfig.cachedMode = PickupMode.MAGNET
        ModConfig.cacheBlacklist = setOf()
        ModConfig.cachedEnabled = true
        PlayerPreferences.unload()
    }

    @Test
    fun `fully inserted drop is removed from the drop list`() {
        val drop = dropOf(fakeStack(10))
        val drops = mutableListOf(drop)

        DirectPickupEvents.collect(playerAccepting(10), drops)

        assertEquals(emptyList<ItemEntity>(), drops)
    }

    @Test
    fun `partially inserted drop keeps exactly the remainder`() {
        val drop = dropOf(fakeStack(10))
        val drops = mutableListOf(drop)

        // The inventory takes 4 and still reports true, like vanilla does for partial insertion.
        DirectPickupEvents.collect(playerAccepting(4), drops)

        assertEquals(listOf(drop), drops)
        val captured = org.mockito.ArgumentCaptor.forClass(ItemStack::class.java)
        verify(drop).item = captured.capture()
        assertEquals(6, captured.value.count) // 4 inserted + 6 remaining = 10
    }

    @Test
    fun `full inventory leaves the drop untouched`() {
        val drop = dropOf(fakeStack(10))
        val drops = mutableListOf(drop)

        DirectPickupEvents.collect(playerAccepting(0), drops)

        assertEquals(listOf(drop), drops)
    }

    @Test
    fun `blacklisted drop is not collected`() {
        ModConfig.cacheBlacklist = setOf(Items.STONE)
        val drop = dropOf(fakeStack(10))
        val player = playerAccepting(10)
        val drops = mutableListOf(drop)

        DirectPickupEvents.collect(player, drops)

        assertEquals(listOf(drop), drops)
        verify(player, never()).inventory
    }

    @Test
    fun `block drops are ignored in MAGNET mode and without a player breaker`() {
        val drop = dropOf(fakeStack(1))
        val drops = mutableListOf<ItemEntity>(drop)
        val event = mock(BlockDropsEvent::class.java)
        whenever(event.drops).thenReturn(drops)
        val player = playerAccepting(1)
        whenever(event.breaker).thenReturn(player)

        ModConfig.cachedMode = PickupMode.MAGNET
        DirectPickupEvents.onBlockDrops(event)
        assertEquals(listOf(drop), drops)

        ModConfig.cachedMode = PickupMode.DIRECT
        whenever(event.breaker).thenReturn(null) // dispenser, piston, fire...
        DirectPickupEvents.onBlockDrops(event)
        assertEquals(listOf(drop), drops)
    }

    @Test
    fun `block drops of a player are collected in DIRECT and HYBRID mode`() {
        for (mode in listOf(PickupMode.DIRECT, PickupMode.HYBRID)) {
            ModConfig.cachedMode = mode
            val drops = mutableListOf(dropOf(fakeStack(1)))
            val event = mock(BlockDropsEvent::class.java)
            whenever(event.drops).thenReturn(drops)
            val player = playerAccepting(1)
            whenever(event.breaker).thenReturn(player)

            DirectPickupEvents.onBlockDrops(event)

            assertEquals(0, drops.size, "mode $mode")
        }
    }

    @Test
    fun `creative players are skipped so their loot is not deleted`() {
        val drop = dropOf(fakeStack(5))
        val drops = mutableListOf(drop)
        val player = playerAccepting(5)
        whenever(player.hasInfiniteMaterials()).thenReturn(true)

        DirectPickupEvents.collect(player, drops)

        assertEquals(listOf(drop), drops)
        verify(player, never()).inventory
    }

    @Test
    fun `mob drops are collected for the killing player but not for player deaths or other sources`() {
        ModConfig.cachedMode = PickupMode.DIRECT
        val killer = playerAccepting(1)
        val source = mock(DamageSource::class.java)
        whenever(source.entity).thenReturn(killer)

        val mobDrops = mutableListOf(dropOf(fakeStack(1)))
        DirectPickupEvents.onLivingDrops(livingDrops(mock(LivingEntity::class.java), source, mobDrops))
        assertTrue(mobDrops.isEmpty())

        val playerDeathDrops = mutableListOf(dropOf(fakeStack(1)))
        DirectPickupEvents.onLivingDrops(livingDrops(playerAccepting(1), source, playerDeathDrops))
        assertEquals(1, playerDeathDrops.size)

        val unattributed = mock(DamageSource::class.java) // lava, fall damage, dispenser...
        val otherDrops = mutableListOf(dropOf(fakeStack(1)))
        DirectPickupEvents.onLivingDrops(livingDrops(mock(LivingEntity::class.java), unattributed, otherDrops))
        assertEquals(1, otherDrops.size)

        ModConfig.cachedMode = PickupMode.MAGNET
        val magnetDrops = mutableListOf(dropOf(fakeStack(1)))
        DirectPickupEvents.onLivingDrops(livingDrops(mock(LivingEntity::class.java), source, magnetDrops))
        assertEquals(1, magnetDrops.size)
    }

    @Test
    fun `a pickup Pre listener that forbids the pickup keeps the drop`() {
        val listener = java.util.function.Consumer<net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent.Pre> {
            it.setCanPickup(net.minecraft.util.TriState.FALSE)
        }
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(listener)
        try {
            val drop = dropOf(fakeStack(3))
            val drops = mutableListOf(drop)
            DirectPickupEvents.collect(playerAccepting(3), drops)
            assertEquals(listOf(drop), drops)
        } finally {
            net.neoforged.neoforge.common.NeoForge.EVENT_BUS.unregister(listener)
        }
    }

    @Test
    fun `experience is left untouched outside DIRECT mode and when the option is off`() {
        val event = mock(net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent::class.java)
        whenever(event.entity).thenReturn(mock(LivingEntity::class.java))
        val killer = playerAccepting(1)
        whenever(event.attackingPlayer).thenReturn(killer)
        whenever(event.droppedExperience).thenReturn(5)

        ModConfig.cachedMode = PickupMode.MAGNET
        ModConfig.cachedDirectMobExperience = true
        DirectPickupEvents.onLivingExperience(event)

        ModConfig.cachedMode = PickupMode.DIRECT
        ModConfig.cachedDirectMobExperience = false
        DirectPickupEvents.onLivingExperience(event)

        verify(event, never()).droppedExperience = any(Int::class.java)
        ModConfig.cachedDirectMobExperience = false
    }


    @Test
    fun `players who cannot receive pickups are skipped`() {
        val cases = mapOf<String, (ServerPlayer) -> Unit>(
            "dead" to { whenever(it.isAlive).thenReturn(false) },
            "spectator" to { whenever(it.isSpectator).thenReturn(true) },
            "fake player" to { },
        )
        for ((name, setup) in cases) {
            val player = if (name == "fake player") mock(net.neoforged.neoforge.common.util.FakePlayer::class.java) else playerAccepting(10)
            if (name == "fake player") {
                whenever(player.isAlive).thenReturn(true)
                whenever(player.inventory).thenReturn(mock(Inventory::class.java))
            }
            setup(player)
            val drops = mutableListOf(dropOf(fakeStack(1)))

            DirectPickupEvents.collect(player, drops)

            assertEquals(1, drops.size, name)
        }
    }

    @Test
    fun `nothing is collected while the master switch is off or the player opted out`() {
        val drops = mutableListOf(dropOf(fakeStack(1)))
        val player = playerAccepting(10)

        ModConfig.cachedEnabled = false
        DirectPickupEvents.collect(player, drops)
        assertEquals(1, drops.size)
        ModConfig.cachedEnabled = true

        val optedOut = java.util.UUID.randomUUID()
        whenever(player.uuid).thenReturn(optedOut)
        PlayerPreferences.current.setEnabled(optedOut, false)
        try {
            DirectPickupEvents.collect(player, drops)
            assertEquals(1, drops.size)
        } finally {
            PlayerPreferences.unload()
        }
    }

    @Test
    fun `an empty drop list does nothing and no sound is played`() {
        val player = playerAccepting(10)

        DirectPickupEvents.collect(player, mutableListOf())

        assertEquals(0, soundCount(player))
    }

    @Test
    fun `the pickup sound plays once per collection and only when something moved`() {
        val moved = playerAccepting(10)
        DirectPickupEvents.collect(moved, mutableListOf(dropOf(fakeStack(1)), dropOf(fakeStack(2))))
        assertEquals(1, soundCount(moved))

        val full = playerAccepting(0)
        DirectPickupEvents.collect(full, mutableListOf(dropOf(fakeStack(1))))
        assertEquals(0, soundCount(full))
    }

    @Test
    fun `a blacklisted drop does not stop the following drops from being collected`() {
        ModConfig.cacheBlacklist = setOf(Items.STONE)
        val blocked = dropOf(fakeStack(1, Items.STONE))
        val allowed = dropOf(fakeStack(1, Items.SAND))
        val drops = mutableListOf(blocked, allowed)

        DirectPickupEvents.collect(playerAccepting(10), drops)

        assertEquals(listOf(blocked), drops)
    }

    @Test
    fun `block experience stays with the world unless the option is on and there is something to give`() {
        ModConfig.cachedMode = PickupMode.DIRECT
        val player = playerAccepting(1)
        val event = mock(BlockDropsEvent::class.java)
        whenever(event.drops).thenReturn(mutableListOf())
        whenever(event.breaker).thenReturn(player)
        whenever(event.droppedExperience).thenReturn(7)

        ModConfig.cachedDirectBlockExperience = false
        DirectPickupEvents.onBlockDrops(event)

        ModConfig.cachedDirectBlockExperience = true
        whenever(player.hasInfiniteMaterials()).thenReturn(true) // creative
        DirectPickupEvents.onBlockDrops(event)

        whenever(player.hasInfiniteMaterials()).thenReturn(false)
        whenever(event.droppedExperience).thenReturn(0) // nothing to award
        DirectPickupEvents.onBlockDrops(event)

        verify(event, never()).droppedExperience = any(Int::class.java)
        ModConfig.cachedDirectBlockExperience = false
    }

    @Test
    fun `mob experience is only for a surviving server player killer of a mob`() {
        ModConfig.cachedMode = PickupMode.DIRECT
        ModConfig.cachedDirectMobExperience = true
        val event = mock(net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent::class.java)
        whenever(event.droppedExperience).thenReturn(5)

        val dyingPlayer = playerAccepting(1)
        val killer = playerAccepting(1)
        whenever(event.entity).thenReturn(dyingPlayer) // a player died: not mob experience
        whenever(event.attackingPlayer).thenReturn(killer)
        DirectPickupEvents.onLivingExperience(event)

        whenever(event.entity).thenReturn(mock(LivingEntity::class.java))
        whenever(event.attackingPlayer).thenReturn(null) // no killer
        DirectPickupEvents.onLivingExperience(event)

        val plainPlayer = mock(net.minecraft.world.entity.player.Player::class.java)
        whenever(event.attackingPlayer).thenReturn(plainPlayer) // not a server player
        DirectPickupEvents.onLivingExperience(event)

        val creative = playerAccepting(1)
        whenever(creative.hasInfiniteMaterials()).thenReturn(true)
        whenever(event.attackingPlayer).thenReturn(creative)
        DirectPickupEvents.onLivingExperience(event)

        verify(event, never()).droppedExperience = any(Int::class.java)
        ModConfig.cachedDirectMobExperience = false
    }

    // --- helpers ---

    private fun livingDrops(entity: LivingEntity, source: DamageSource, drops: MutableCollection<ItemEntity>): LivingDropsEvent {
        val event = mock(LivingDropsEvent::class.java)
        whenever(event.entity).thenReturn(entity)
        whenever(event.source).thenReturn(source)
        whenever(event.drops).thenReturn(drops)
        return event
    }


    /** Real ItemStacks cannot be built here (item components are not bound outside a running server). */
    private fun fakeStack(initial: Int, item: net.minecraft.world.item.Item = Items.STONE): ItemStack {
        var count = initial
        val stack = mock(ItemStack::class.java)
        whenever(stack.count).thenAnswer { count }
        whenever(stack.isEmpty).thenAnswer { count <= 0 }
        whenever(stack.item).thenReturn(item)
        whenever(stack.copy()).thenAnswer { fakeStack(count, item) }
        org.mockito.Mockito.doAnswer { count -= it.getArgument<Int>(0); null }.`when`(stack).shrink(any(Int::class.java))
        return stack
    }

    private fun soundCount(player: ServerPlayer): Int =
        org.mockito.Mockito.mockingDetails(player.level()).invocations.count { it.method.name == "playSound" }

    private fun dropOf(stack: ItemStack): ItemEntity {
        val entity = mock(ItemEntity::class.java)
        whenever(entity.item).thenReturn(stack)
        return entity
    }

    /** A player whose inventory accepts at most [capacity] items per add call and reports true if any moved. */
    private fun playerAccepting(capacity: Int): ServerPlayer {
        val inventory = mock(Inventory::class.java)
        whenever(inventory.add(any(ItemStack::class.java))).thenAnswer { call ->
            val stack = call.getArgument<ItemStack>(0)
            val moved = minOf(capacity, stack.count)
            stack.shrink(moved)
            moved > 0
        }
        val player = mock(ServerPlayer::class.java)
        whenever(player.level()).thenReturn(mock(ServerLevel::class.java))
        whenever(player.blockPosition()).thenReturn(BlockPos.ZERO)
        whenever(player.isAlive).thenReturn(true)
        whenever(player.isSpectator).thenReturn(false)
        whenever(player.inventory).thenReturn(inventory)
        return player
    }
}
