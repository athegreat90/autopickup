package de.alexandermora.autopickupmod

import org.junit.jupiter.api.Test
import net.neoforged.fml.config.ModConfig.Type
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertSame

class ServerAutoPickupModTest {

    @Test
    fun `modid constant matches expected value`() {
        assertEquals("autopickupmod", ServerAutoPickupMod.MODID)
    }

    @Test
    fun `config is registered as the local type loaded on both sides, not by enum position`() {
        assertSame(Type.LOCAL, ServerAutoPickupMod.configType())
    }
}
