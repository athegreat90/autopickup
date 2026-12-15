package de.alexandermora.autopickupmod

import com.mojang.brigadier.Command
import com.mojang.brigadier.CommandDispatcher
import com.mojang.brigadier.context.CommandContext
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.commands.arguments.EntityArgument
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.neoforge.event.RegisterCommandsEvent

/**
 * `/autopickup [on|off|toggle|status]`: lets a player opt out of automatic pickup, and
 * `/autopickup admin player <player> <on|off|status>` (game master) sets or reads another player's choice. While
 * `allow_player_toggle` is false every stored choice, an admin's included, is ignored (see
 * [PlayerPreferences.isEnabledFor]); `status` shows that flag. Messages carry English fallbacks because players without the mod installed cannot
 * resolve translation keys.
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
                .then(Commands.literal("toggle").executes { toggle(it) })
                .then(
                    Commands.literal("admin")
                        .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                        .then(
                            Commands.literal("player").then(
                                Commands.argument("target", EntityArgument.player())
                                    .then(Commands.literal("on").executes { adminSet(it, true) })
                                    .then(Commands.literal("off").executes { adminSet(it, false) })
                                    .then(Commands.literal("status").executes { adminStatus(it) }),
                            ),
                        ),
                ),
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

    private fun adminSet(ctx: CommandContext<CommandSourceStack>, enabled: Boolean): Int =
        adminSet(ctx.source, EntityArgument.getPlayer(ctx, "target"), enabled)

    internal fun adminSet(source: CommandSourceStack, target: ServerPlayer, enabled: Boolean): Int {
        PlayerPreferences.current.setEnabled(target.uuid, enabled)
        val state = if (enabled) "on" else "off"
        source.sendSuccess(
            { Component.translatableWithFallback("autopickupmod.command.admin.set", "Auto pickup for %s is now %s.", target.name, state) },
            true,
        )
        return Command.SINGLE_SUCCESS
    }

    private fun adminStatus(ctx: CommandContext<CommandSourceStack>): Int {
        val target = EntityArgument.getPlayer(ctx, "target")
        val own = PlayerPreferences.current.isEnabled(target.uuid)
        val state = if (ModConfig.cachedEnabled && PlayerPreferences.isEnabledFor(target.uuid)) "on" else "off"
        val fallback = "Auto pickup for %s is $state (own choice: ${if (own) "on" else "off"}, players may toggle: ${ModConfig.cachedAllowPlayerToggle})."
        ctx.source.sendSuccess({ Component.translatableWithFallback("autopickupmod.command.admin.status", fallback, target.name) }, false)
        return Command.SINGLE_SUCCESS
    }

    private fun effective(uuid: java.util.UUID) = ModConfig.cachedEnabled && PlayerPreferences.isEnabledFor(uuid)

    private fun reply(ctx: CommandContext<CommandSourceStack>, key: String, fallback: String) =
        ctx.source.sendSuccess({ Component.translatableWithFallback(key, fallback) }, false)
}
