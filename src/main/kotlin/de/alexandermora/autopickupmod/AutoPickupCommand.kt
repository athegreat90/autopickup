package de.alexandermora.autopickupmod

import com.mojang.brigadier.Command
import com.mojang.brigadier.CommandDispatcher
import com.mojang.brigadier.context.CommandContext
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.network.chat.Component
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.neoforge.event.RegisterCommandsEvent

/**
 * `/autopickup [on|off|toggle|status]`: lets a player opt out of automatic pickup. Messages carry English fallbacks
 * because players without the mod installed cannot resolve translation keys.
 */
object AutoPickupCommand {

    @SubscribeEvent
    fun onRegisterCommands(event: RegisterCommandsEvent) = register(event.dispatcher)

    internal fun register(dispatcher: CommandDispatcher<CommandSourceStack>) {
        dispatcher.register(
            Commands.literal("autopickup")
                .executes { status(it) }
                .then(Commands.literal("status").executes { status(it) })
                .then(Commands.literal("on").executes { set(it, true) })
                .then(Commands.literal("off").executes { set(it, false) })
                .then(Commands.literal("toggle").executes { toggle(it) }),
        )
    }

    private fun status(ctx: CommandContext<CommandSourceStack>): Int {
        val player = ctx.source.playerOrException
        val state = if (effective(player.uuid)) "on" else "off"
        reply(ctx, "autopickupmod.command.status", "Auto pickup is $state (mode ${ModConfig.cachedMode}).")
        return Command.SINGLE_SUCCESS
    }

    private fun toggle(ctx: CommandContext<CommandSourceStack>): Int =
        set(ctx, !PlayerPreferences.current.isEnabled(ctx.source.playerOrException.uuid))

    private fun set(ctx: CommandContext<CommandSourceStack>, enabled: Boolean): Int {
        if (!ModConfig.cachedAllowPlayerToggle) {
            reply(ctx, "autopickupmod.command.locked", "The server does not allow changing auto pickup.")
            return 0
        }
        PlayerPreferences.current.setEnabled(ctx.source.playerOrException.uuid, enabled)
        reply(ctx, "autopickupmod.command.changed", "Auto pickup is now ${if (enabled) "on" else "off"}.")
        return Command.SINGLE_SUCCESS
    }

    private fun effective(uuid: java.util.UUID) = ModConfig.cachedEnabled && PlayerPreferences.isEnabledFor(uuid)

    private fun reply(ctx: CommandContext<CommandSourceStack>, key: String, fallback: String) =
        ctx.source.sendSuccess({ Component.translatableWithFallback(key, fallback) }, false)
}
