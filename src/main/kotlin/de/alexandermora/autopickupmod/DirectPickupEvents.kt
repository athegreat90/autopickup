package de.alexandermora.autopickupmod

import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.player.Player
import net.neoforged.bus.api.EventPriority
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent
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
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    fun onLivingDrops(event: LivingDropsEvent) {
        if (!ModConfig.cachedMode.direct || event.entity is Player) return
        val player = event.source.entity as? ServerPlayer ?: return
        collect(player, event.drops)
    }

    /** Inserts each drop; fully inserted ones are removed from [drops], partial ones keep only the remainder. */
    internal fun collect(player: ServerPlayer, drops: MutableCollection<ItemEntity>) {
        // Creative inventories "accept" everything by deleting it, which would silently destroy mob loot.
        if (!PickupService.isEligible(player) || player.hasInfiniteMaterials() || drops.isEmpty()) return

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
