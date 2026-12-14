package de.alexandermora.autopickupmod

import net.minecraft.server.level.ServerPlayer
import net.minecraft.sounds.SoundEvents
import net.minecraft.sounds.SoundSource
import net.minecraft.stats.Stats
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.ItemStack
import net.neoforged.neoforge.common.util.FakePlayer
import net.neoforged.neoforge.event.EventHooks

/** Rules shared by every pickup strategy, so MAGNET and DIRECT agree on who and what may be collected. */
object PickupService {

    fun isEligible(player: ServerPlayer): Boolean =
        player.isAlive && !player.isSpectator && player !is FakePlayer

    fun isCollectable(stack: ItemStack): Boolean = !stack.isEmpty && !BlacklistHelper.isBlacklisted(stack)

    /**
     * Inserts [drop]'s stack for drops that are not in the world yet (so vanilla `playerTouch` cannot be used).
     * Mirrors what `playerTouch` does: pickup Pre/Post events and the picked-up statistic.
     * Returns what did not fit (empty when everything was inserted). `Inventory.add` returns true on partial
     * insertion too, so only the remaining count is trusted.
     */
    fun insert(player: ServerPlayer, drop: ItemEntity): ItemStack {
        val original = drop.item
        if (EventHooks.fireItemPickupPre(drop, player).canPickup().isFalse) {
            return original
        }

        val remainder = original.copy()
        player.inventory.add(remainder)

        val moved = original.count - remainder.count
        if (moved > 0) {
            EventHooks.fireItemPickupPost(drop, player, original.copy())
            player.awardStat(Stats.ITEM_PICKED_UP.get(original.item), moved)
        }
        return remainder
    }

    fun playPickupSound(player: ServerPlayer) {
        player.level().playSound(null, player.blockPosition(), SoundEvents.ITEM_PICKUP, SoundSource.PLAYERS, 0.2f, 1.0f)
    }
}
