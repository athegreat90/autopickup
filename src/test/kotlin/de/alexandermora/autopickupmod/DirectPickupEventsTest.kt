package de.alexandermora.autopickupmod

import net.minecraft.SharedConstants
import net.minecraft.server.Bootstrap
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.neoforged.neoforge.event.level.BlockDropsEvent
import org.junit.jupiter.api.AfterEach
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

    // --- helpers ---

    /** Real ItemStacks cannot be built here (item components are not bound outside a running server). */
    private fun fakeStack(initial: Int): ItemStack {
        var count = initial
        val stack = mock(ItemStack::class.java)
        whenever(stack.count).thenAnswer { count }
        whenever(stack.isEmpty).thenAnswer { count <= 0 }
        whenever(stack.item).thenReturn(Items.STONE)
        whenever(stack.copy()).thenAnswer { fakeStack(count) }
        org.mockito.Mockito.doAnswer { count -= it.getArgument<Int>(0); null }.`when`(stack).shrink(any(Int::class.java))
        return stack
    }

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
        whenever(player.isAlive).thenReturn(true)
        whenever(player.isSpectator).thenReturn(false)
        whenever(player.inventory).thenReturn(inventory)
        return player
    }
}
