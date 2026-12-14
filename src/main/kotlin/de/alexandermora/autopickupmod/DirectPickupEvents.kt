package de.alexandermora.autopickupmod

import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.player.Player
import net.neoforged.bus.api.EventPriority
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent
import net.neoforged.neoforge.event.entity.living.LivingExperienceDropEvent
import net.neoforged.neoforge.event.level.BlockDropsEvent

/**
 * DIRECT mode: moves drops caused by a player into that player's inventory before the item entities exist.
 * No world scanning. Drops without an identifiable player (dispensers, pistons, farms, fire...) are left alone, and
 * whatever does not fit stays in the drop list, so it spawns normally.
 */
object DirectPickupEvents {

    // LOWEST so other mods can add, change or cancel drops first; cancelled events are not delivered.
    @SubscribeEvent(priority = EventPriority.LOWEST)
    fun onBlockDrops(event: BlockDropsEvent) {
        if (!ModConfig.cachedMode.direct) return
        val player = event.breaker as? ServerPlayer ?: return
        collect(player, event.drops)
        if (ModConfig.cachedDirectBlockExperience && canCollectFor(player) &&
            PickupService.awardExperience(player, event.droppedExperience)
        ) {
            event.droppedExperience = 0
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    fun onLivingExperience(event: LivingExperienceDropEvent) {
        if (!ModConfig.cachedMode.direct || !ModConfig.cachedDirectMobExperience || event.entity is Player) return
        val player = event.attackingPlayer as? ServerPlayer ?: return
        if (canCollectFor(player) && PickupService.awardExperience(player, event.droppedExperience)) {
            event.droppedExperience = 0
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    fun onLivingDrops(event: LivingDropsEvent) {
        if (!ModConfig.cachedMode.direct || event.entity is Player) return
        val player = event.source.entity as? ServerPlayer ?: return
        collect(player, event.drops)
    }

    // Creative inventories "accept" everything by deleting it, which would silently destroy mob loot.
    private fun canCollectFor(player: ServerPlayer) = PickupService.isEligible(player) && !player.hasInfiniteMaterials()

    /** Inserts each drop; fully inserted ones are removed from [drops], partial ones keep only the remainder. */
    internal fun collect(player: ServerPlayer, drops: MutableCollection<ItemEntity>) {
        if (!canCollectFor(player) || drops.isEmpty()) return

        var movedAny = false
        val iterator = drops.iterator()
        while (iterator.hasNext()) {
            val drop = iterator.next()
            val before = drop.item
            if (!PickupService.isCollectable(before)) continue

            val remainder = PickupService.insert(player, drop)
            if (remainder.count == before.count) continue // nothing moved

            movedAny = true
            if (remainder.isEmpty) iterator.remove() else drop.item = remainder
        }
        if (movedAny) PickupService.playPickupSound(player)
    }
}
