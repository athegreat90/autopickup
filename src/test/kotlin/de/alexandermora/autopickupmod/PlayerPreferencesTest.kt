package de.alexandermora.autopickupmod

import com.mojang.serialization.JsonOps
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.util.UUID

@Tag("minecraft")
class PlayerPreferencesTest {

    @AfterEach
    fun reset() {
        ModConfig.cachedAllowPlayerToggle = true
        PlayerPreferences.unload()
    }

    @Test
    fun `players are enabled by default and opt-outs are tracked per uuid`() {
        val prefs = PlayerPreferences()
        val a = UUID.randomUUID()
        val b = UUID.randomUUID()

        prefs.setEnabled(a, false)

        assertFalse(prefs.isEnabled(a))
        assertTrue(prefs.isEnabled(b))
        prefs.setEnabled(a, true)
        assertTrue(prefs.isEnabled(a))
    }

    @Test
    fun `opt-outs survive an encode and decode round trip`() {
        val a = UUID.randomUUID()
        val prefs = PlayerPreferences().also { it.setEnabled(a, false) }

        val json = PlayerPreferences.CODEC.encodeStart(JsonOps.INSTANCE, prefs).getOrThrow()
        val decoded = PlayerPreferences.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow()

        assertFalse(decoded.isEnabled(a))
        assertTrue(decoded.isEnabled(UUID.randomUUID()))
        assertEquals(1, json.asJsonArray.size())
    }

    @Test
    fun `changes mark the data dirty so the world saves them`() {
        val prefs = PlayerPreferences()
        val a = UUID.randomUUID()
        assertFalse(prefs.isDirty)

        prefs.setEnabled(a, true) // no change
        assertFalse(prefs.isDirty)
        prefs.setEnabled(a, false)
        assertTrue(prefs.isDirty)
    }

    @Test
    fun `the player choice is ignored when the server forbids toggling`() {
        val a = UUID.randomUUID()
        PlayerPreferences.current.setEnabled(a, false)

        ModConfig.cachedAllowPlayerToggle = true
        assertFalse(PlayerPreferences.isEnabledFor(a))

        ModConfig.cachedAllowPlayerToggle = false
        assertTrue(PlayerPreferences.isEnabledFor(a))
    }
}
