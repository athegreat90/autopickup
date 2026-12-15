package de.alexandermora.autopickupmod

import net.neoforged.api.distmarker.Dist
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.common.Mod
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.server.ServerStartedEvent
import net.neoforged.neoforge.event.server.ServerStoppedEvent

@Mod(value = ServerAutoPickupMod.MODID, dist = [Dist.DEDICATED_SERVER])
class ServerAutoPickupDedicatedServer(modBus: IEventBus) {
    init {
        NeoForge.EVENT_BUS.register(PickupEvents)
        NeoForge.EVENT_BUS.register(DirectPickupEvents)
        NeoForge.EVENT_BUS.register(AutoPickupCommand)
        NeoForge.EVENT_BUS.addListener<ServerStartedEvent> { PlayerPreferences.load(it.server) }
        NeoForge.EVENT_BUS.addListener<ServerStoppedEvent> { PlayerPreferences.unload() }
    }
}