package de.alexandermora.autopickupmod

import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.phys.AABB
import net.neoforged.neoforge.event.tick.PlayerTickEvent
import net.neoforged.neoforge.common.util.FakePlayer
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.mockito.ArgumentMatchers.any
import org.mockito.ArgumentMatchers.eq
import org.mockito.Mockito.mock
import org.mockito.Mockito.mockingDetails
import org.mockito.Mockito.never
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when` as whenever

@Tag("minecraft")
class PickupEventsTest {

    @AfterEach
    fun resetConfig() {
        ModConfig.cacheBlacklist = setOf()
        ModConfig.cachedPickupRange = 5.0
        ModConfig.cachedScanInterval = 5
        ModConfig.cachedMaxItemsPerScan = 64
        ModConfig.cachedRequireLineOfSight = false
        ModConfig.cachedProtectionTicks = 100
        ModConfig.cacheWhitelist = setOf()
        ModConfig.cachedMode = PickupMode.MAGNET
        ModConfig.cachedMagnetExperience = false
    }

    @Test
    fun `shouldScan staggers players by entity id`() {
        assertTrue(PickupEvents.shouldScan(10, 0, 5))
        assertFalse(PickupEvents.shouldScan(10, 1, 5))
        assertTrue(PickupEvents.shouldScan(10, 5, 5))
        assertTrue(PickupEvents.shouldScan(9, 1, 5))
        assertTrue(PickupEvents.shouldScan(7, 3, 1)) // interval 1 scans every tick
    }

    @Test
    fun `startIndex rotates through the list and never goes out of range`() {
        assertEquals(0, PickupEvents.startIndex(5, 0))
        assertEquals(2, PickupEvents.startIndex(5, 3))
        assertTrue(PickupEvents.startIndex(Int.MIN_VALUE + 1, 3) in 0..2)
    }

    @Test
    fun `onPlayerTick touches at most max items per scan`() {
        ModConfig.cachedMaxItemsPerScan = 2
        val items = (1..5).map { itemEntityWith(stackOf(mock(Item::class.java))) }
        val player = playerWithItems(items, mock(Inventory::class.java))
        val event = mock(PlayerTickEvent.Post::class.java)
        whenever(event.entity).thenReturn(player)

        PickupEvents.onPlayerTick(event)

        assertEquals(2, items.count { mockingDetails(it).invocations.any { i -> i.method.name == "playerTouch" } })
    }

    @Test
    fun `onPlayerTick blacklisted item skips pickup`() {
        val blacklisted = mock(Item::class.java)
        ModConfig.cacheBlacklist = setOf(blacklisted)

        val stack = mock(ItemStack::class.java)
        whenever(stack.isEmpty).thenReturn(false)
        whenever(stack.item).thenReturn(blacklisted)

        val itemEntity = itemEntityWith(stack)
        val player = playerWithItems(listOf(itemEntity), mock(Inventory::class.java))

        val event = mock(PlayerTickEvent.Post::class.java)
        whenever(event.entity).thenReturn(player)

        PickupEvents.onPlayerTick(event)

        verify(itemEntity, never()).discard()
        verify(player, never()).inventory
    }

    @Test
    fun `onPlayerTick delegates pickup to vanilla playerTouch`() {
        // Inventory insertion, partial stacks, events, stats and discard all live in vanilla playerTouch.
        // Calling Inventory.add ourselves lost the remainder of partially inserted stacks (it returns true then).
        val stack = mock(ItemStack::class.java)
        whenever(stack.isEmpty).thenReturn(false)
        whenever(stack.item).thenReturn(mock(Item::class.java))

        val itemEntity = itemEntityWith(stack)
        val player = playerWithItems(listOf(itemEntity), mock(Inventory::class.java))

        val event = mock(PlayerTickEvent.Post::class.java)
        whenever(event.entity).thenReturn(player)

        PickupEvents.onPlayerTick(event)

        verify(itemEntity).playerTouch(player)
        verify(itemEntity, never()).discard()
        verify(itemEntity, never()).setItem(any())
        verify(player, never()).inventory
    }

    @Test
    fun `onPlayerTick ignores spectators dead players and fake players`() {
        val ineligible = listOf(
            playerWithItems(listOf(), mock(Inventory::class.java)).also { whenever(it.isSpectator).thenReturn(true) },
            playerWithItems(listOf(), mock(Inventory::class.java)).also { whenever(it.isAlive).thenReturn(false) },
            mock(FakePlayer::class.java).also { whenever(it.isAlive).thenReturn(true) },
        )

        for (player in ineligible) {
            assertFalse(PickupService.isEligible(player))
        }
        assertTrue(PickupService.isEligible(playerWithItems(listOf(), mock(Inventory::class.java))))
    }

    @Test
    fun `onPlayerTick with line of sight required skips items behind walls`() {
        ModConfig.cachedRequireLineOfSight = true
        val visible = itemEntityWith(stackOf(mock(Item::class.java)))
        val hidden = itemEntityWith(stackOf(mock(Item::class.java)))
        val player = playerWithItems(listOf(visible, hidden), mock(Inventory::class.java))
        whenever(player.hasLineOfSight(visible)).thenReturn(true)
        whenever(player.hasLineOfSight(hidden)).thenReturn(false)
        val event = mock(PlayerTickEvent.Post::class.java)
        whenever(event.entity).thenReturn(player)

        PickupEvents.onPlayerTick(event)

        verify(visible).playerTouch(player)
        verify(hidden, never()).playerTouch(player)
    }

    @Test
    fun `player thrown items are protected only while young`() {
        val thrower = mock(net.minecraft.world.entity.player.Player::class.java)
        val young = itemEntityWith(stackOf(mock(Item::class.java)))
        whenever(young.owner).thenReturn(thrower)
        whenever(young.age).thenReturn(10)
        val old = itemEntityWith(stackOf(mock(Item::class.java)))
        whenever(old.owner).thenReturn(thrower)
        whenever(old.age).thenReturn(500)
        val naturalDrop = itemEntityWith(stackOf(mock(Item::class.java))) // no owner: mob or block drop

        val player = playerWithItems(listOf(young, old, naturalDrop), mock(Inventory::class.java))
        val event = mock(PlayerTickEvent.Post::class.java)
        whenever(event.entity).thenReturn(player)

        PickupEvents.onPlayerTick(event)

        verify(young, never()).playerTouch(player)
        verify(old).playerTouch(player)
        verify(naturalDrop).playerTouch(player)
    }

    @Test
    fun `protection can be disabled with zero ticks`() {
        ModConfig.cachedProtectionTicks = 0
        val young = itemEntityWith(stackOf(mock(Item::class.java)))
        whenever(young.owner).thenReturn(mock(net.minecraft.world.entity.player.Player::class.java))
        whenever(young.age).thenReturn(1)

        assertFalse(PickupEvents.isProtected(young))
    }

    @Test
    fun `onPlayerTick no nearby items does nothing`() {
        val player = playerWithItems(listOf(), mock(Inventory::class.java))

        val event = mock(PlayerTickEvent.Post::class.java)
        whenever(event.entity).thenReturn(player)

        PickupEvents.onPlayerTick(event)

        verify(player, never()).inventory
    }

    @Test
    fun `onPlayerTick does nothing for non server players, in DIRECT mode and between scan ticks`() {
        val plain = mock(net.minecraft.world.entity.player.Player::class.java)
        val clientEvent = mock(PlayerTickEvent.Post::class.java)
        whenever(clientEvent.entity).thenReturn(plain)
        PickupEvents.onPlayerTick(clientEvent) // must not throw

        val item = itemEntityWith(stackOf(mock(Item::class.java)))
        val direct = playerWithItems(listOf(item), mock(Inventory::class.java))
        val directEvent = mock(PlayerTickEvent.Post::class.java)
        whenever(directEvent.entity).thenReturn(direct)
        ModConfig.cachedMode = PickupMode.DIRECT
        PickupEvents.onPlayerTick(directEvent)
        ModConfig.cachedMode = PickupMode.MAGNET

        val idle = playerWithItems(listOf(item), mock(Inventory::class.java))
        idle.tickCount = 1 // (1 + id 0) % 5 != 0: this player scans on another tick
        val idleEvent = mock(PlayerTickEvent.Post::class.java)
        whenever(idleEvent.entity).thenReturn(idle)
        PickupEvents.onPlayerTick(idleEvent)

        verify(item, never()).playerTouch(any())
        verify(direct, never()).level()
        verify(idle, never()).level()
    }

    @Test
    fun `experience orbs are absorbed only when the option is on, capped by the per scan budget`() {
        val orbs = (1..3).map { mock(net.minecraft.world.entity.ExperienceOrb::class.java).also { o -> whenever(o.isAlive).thenReturn(true) } }
        val player = playerWithItems(listOf(), mock(Inventory::class.java))
        whenever(player.level().getEntitiesOfClass(eq(net.minecraft.world.entity.ExperienceOrb::class.java), any(AABB::class.java), any()))
            .thenReturn(orbs)
        val event = mock(PlayerTickEvent.Post::class.java)
        whenever(event.entity).thenReturn(player)

        ModConfig.cachedMagnetExperience = false
        PickupEvents.onPlayerTick(event)
        assertEquals(0, orbs.count { mockingDetails(it).invocations.any { i -> i.method.name == "playerTouch" } })

        ModConfig.cachedMagnetExperience = true
        ModConfig.cachedMaxItemsPerScan = 2
        try {
            PickupEvents.onPlayerTick(event)
        } finally {
            ModConfig.cachedMagnetExperience = false
        }
        assertEquals(2, orbs.count { mockingDetails(it).invocations.any { i -> i.method.name == "playerTouch" } })
    }

    @Test
    fun `experience orbs are also absorbed in a scan that found items`() {
        val item = itemEntityWith(stackOf(mock(Item::class.java)))
        val orb = mock(net.minecraft.world.entity.ExperienceOrb::class.java)
        whenever(orb.isAlive).thenReturn(true)
        val player = playerWithItems(listOf(item), mock(Inventory::class.java))
        whenever(player.level().getEntitiesOfClass(eq(net.minecraft.world.entity.ExperienceOrb::class.java), any(AABB::class.java), any()))
            .thenReturn(listOf(orb))
        val event = mock(PlayerTickEvent.Post::class.java)
        whenever(event.entity).thenReturn(player)
        ModConfig.cachedMagnetExperience = true
        try {
            PickupEvents.onPlayerTick(event)
        } finally {
            ModConfig.cachedMagnetExperience = false
        }

        verify(item).playerTouch(player)
        verify(orb).playerTouch(player)
    }

    // --- helpers ---

    private fun stackOf(item: Item): ItemStack {
        val stack = mock(ItemStack::class.java)
        whenever(stack.isEmpty).thenReturn(false)
        whenever(stack.item).thenReturn(item)
        return stack
    }

    private fun itemEntityWith(stack: ItemStack): ItemEntity {
        val entity = mock(ItemEntity::class.java)
        whenever(entity.isAlive).thenReturn(true)
        whenever(entity.hasPickUpDelay()).thenReturn(false)
        whenever(entity.item).thenReturn(stack)
        return entity
    }

    private fun playerWithItems(items: List<ItemEntity>, inventory: Inventory): ServerPlayer {
        val level = mock(ServerLevel::class.java)
        whenever(level.isClientSide).thenReturn(false)
        whenever(
            level.getEntitiesOfClass(eq(ItemEntity::class.java), any(AABB::class.java), any())
        ).thenReturn(items)

        val player = mock(ServerPlayer::class.java)
        whenever(player.level()).thenReturn(level)
        whenever(player.boundingBox).thenReturn(AABB(0.0, 0.0, 0.0, 1.0, 2.0, 1.0))
        whenever(player.inventory).thenReturn(inventory)
        whenever(player.isAlive).thenReturn(true)
        whenever(player.isSpectator).thenReturn(false)
        return player
    }
}