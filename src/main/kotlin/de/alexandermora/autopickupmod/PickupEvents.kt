package de.alexandermora.autopickupmod

import net.minecraft.server.level.ServerPlayer
import net.minecraft.world.entity.item.ItemEntity
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.neoforge.common.util.FakePlayer
import net.neoforged.neoforge.event.tick.EntityTickEvent

object PickupEvents {

    @SubscribeEvent
    fun onEntityTick(event: EntityTickEvent.Post) {
        val player = event.entity as? ServerPlayer ?: return

        val serverLevel = player.level()

        if (serverLevel.isClientSide) {
            return
        }

        if (!isEligible(player)) {
            return
        }

        val range = ModConfig.cachedPickupRange
        val box = player.boundingBox.inflate(range)

        val nearbyItems = serverLevel.getEntitiesOfClass(
            ItemEntity::class.java,
            box
        ) { item -> item.isAlive && !item.hasPickUpDelay() && !item.item.isEmpty }

        for (itemEntity in nearbyItems) {
            if (BlacklistHelper.isBlacklisted(itemEntity.item)) {
                continue
            }

            // Vanilla pickup path: fires ItemEntityPickupEvent.Pre/Post, honours the item's target, inserts,
            // handles partial stacks, awards stats/advancements and discards the entity only when empty.
            itemEntity.playerTouch(player)
        }
    }

    internal fun isEligible(player: ServerPlayer): Boolean =
        player.isAlive && !player.isSpectator && player !is FakePlayer
}
