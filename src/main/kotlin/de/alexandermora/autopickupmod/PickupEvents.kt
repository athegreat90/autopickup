package de.alexandermora.autopickupmod

import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.ExperienceOrb
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.phys.AABB
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.neoforge.event.tick.PlayerTickEvent

object PickupEvents {

    @SubscribeEvent
    fun onPlayerTick(event: PlayerTickEvent.Post) {
        val player = event.entity as? ServerPlayer ?: return

        if (!ModConfig.cachedMode.magnet || !shouldScan(player.tickCount, player.id, ModConfig.cachedScanInterval) || !PickupService.isEligible(player)) {
            return
        }

        val serverLevel = player.level()
        val box = player.boundingBox.inflate(ModConfig.cachedPickupRange)

        val nearbyItems = serverLevel.getEntitiesOfClass(
            ItemEntity::class.java,
            box
        ) { item -> item.isAlive && !item.hasPickUpDelay() && !item.item.isEmpty }

        val size = nearbyItems.size
        if (size == 0) {
            collectExperience(player, box)
            return
        }

        // Budget: touch at most `max` items per scan, starting at a rotating offset so items that cannot be
        // picked up (full inventory, cancelled by another mod) do not starve the ones behind them.
        val budget = minOf(size, ModConfig.cachedMaxItemsPerScan)
        val start = startIndex(player.tickCount / ModConfig.cachedScanInterval, size)
        for (n in 0 until budget) {
            val itemEntity = nearbyItems[(start + n) % size]
            if (!PickupService.isCollectable(itemEntity.item)) {
                continue
            }

            if (isProtected(itemEntity)) {
                continue
            }

            if (ModConfig.cachedRequireLineOfSight && !player.hasLineOfSight(itemEntity)) {
                continue
            }

            // Vanilla pickup path: fires ItemEntityPickupEvent.Pre/Post, honours the item's target, inserts,
            // handles partial stacks, awards stats/advancements and discards the entity only when empty.
            itemEntity.playerTouch(player)
        }
        collectExperience(player, box)
    }

    private fun collectExperience(player: ServerPlayer, box: AABB) {
        if (!ModConfig.cachedMagnetExperience) return
        val orbs = player.level().getEntitiesOfClass(ExperienceOrb::class.java, box) { it.isAlive }
        for (n in 0 until minOf(orbs.size, ModConfig.cachedMaxItemsPerScan)) {
            PickupService.absorb(player, orbs[n])
        }
    }

    /** Items thrown by a player are left alone for a while so they can be passed around or recovered on purpose. */
    internal fun isProtected(item: ItemEntity): Boolean =
        ModConfig.cachedProtectionTicks > 0 && item.age < ModConfig.cachedProtectionTicks && item.owner is Player

    /** Players are staggered by entity id so they do not all scan on the same tick. */
    internal fun shouldScan(tickCount: Int, entityId: Int, interval: Int): Boolean =
        interval <= 1 || (tickCount + entityId) % interval == 0

    internal fun startIndex(scanNumber: Int, size: Int): Int = if (size == 0) 0 else Math.floorMod(scanNumber, size)
}
