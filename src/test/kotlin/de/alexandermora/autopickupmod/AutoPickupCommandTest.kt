package de.alexandermora.autopickupmod

import com.mojang.brigadier.CommandDispatcher
import net.minecraft.commands.CommandSourceStack
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.contents.TranslatableContents
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.players.PlayerList
import net.minecraft.server.permissions.PermissionSet
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.mockito.ArgumentCaptor
import org.mockito.Mockito.mock
import org.mockito.Mockito.verify
import org.mockito.Mockito.`when`
import java.util.UUID
import java.util.function.Supplier

@Tag("minecraft")
class AutoPickupCommandTest {

    private val uuid: UUID = UUID.randomUUID()
    private val dispatcher = CommandDispatcher<CommandSourceStack>()
    private val source: CommandSourceStack = mock(CommandSourceStack::class.java)

    @BeforeEach
    fun setUp() {
        val player = mock(ServerPlayer::class.java)
        `when`(player.uuid).thenReturn(uuid)
        `when`(source.playerOrException).thenReturn(player)
        PlayerPreferences.unload()
        ModConfig.cachedEnabled = true
        ModConfig.cachedAllowPlayerToggle = true
        AutoPickupCommand.register(dispatcher)
    }

    @AfterEach
    fun reset() {
        ModConfig.cachedEnabled = true
        ModConfig.cachedAllowPlayerToggle = true
        PlayerPreferences.unload()
    }

    /** Runs a command and returns its result plus the translation key and English fallback that were sent. */
    private fun run(command: String): Triple<Int, String, String> {
        val result = dispatcher.execute(command, source)
        @Suppress("UNCHECKED_CAST")
        val captor = ArgumentCaptor.forClass(Supplier::class.java) as ArgumentCaptor<Supplier<Component>>
        verify(source).sendSuccess(captor.capture(), org.mockito.ArgumentMatchers.eq(false))
        val contents = captor.value.get().contents as TranslatableContents
        return Triple(result, contents.key, contents.fallback ?: "")
    }

    @Test
    fun `status reports on with the mode, and a bare command is the same as status`() {
        val (result, key, text) = run("autopickup status")

        assertEquals(1, result)
        assertEquals("autopickupmod.command.status", key)
        assertEquals("Auto pickup is on (mode ${ModConfig.cachedMode}).", text)
    }

    @Test
    fun `off stores the opt-out and on removes it`() {
        assertEquals("Auto pickup is now off.", run("autopickup off").third)
        assertFalse(PlayerPreferences.current.isEnabled(uuid))
    }

    @Test
    fun `on re-enables a player who opted out`() {
        PlayerPreferences.current.setEnabled(uuid, false)

        assertEquals("Auto pickup is now on.", run("autopickup on").third)
        assertTrue(PlayerPreferences.current.isEnabled(uuid))
    }

    @Test
    fun `toggle flips the stored preference`() {
        assertEquals("Auto pickup is now off.", run("autopickup toggle").third)
        assertFalse(PlayerPreferences.current.isEnabled(uuid))
    }

    @Test
    fun `status says off while the master switch is off`() {
        ModConfig.cachedEnabled = false

        assertTrue(run("autopickup").third.startsWith("Auto pickup is off"))
    }

    @Test
    fun `changing the preference is refused and returns 0 when the server forbids it`() {
        ModConfig.cachedAllowPlayerToggle = false

        val (result, key, text) = run("autopickup off")

        assertEquals(0, result)
        assertEquals("autopickupmod.command.locked", key)
        assertEquals("The server does not allow changing auto pickup.", text)
        assertTrue(PlayerPreferences.current.isEnabled(uuid))
    }

    @Test
    fun `the admin subtree is hidden from players without game master permission`() {
        val admin = dispatcher.root.getChild("autopickup").getChild("admin")

        `when`(source.permissions()).thenReturn(PermissionSet.NO_PERMISSIONS)
        assertFalse(admin.canUse(source))
        `when`(source.permissions()).thenReturn(PermissionSet.ALL_PERMISSIONS)
        assertTrue(admin.canUse(source))
    }

    @Test
    fun `admin set stores only the target's choice and leaves other players alone`() {
        ModConfig.cachedAllowPlayerToggle = false
        val target = mock(ServerPlayer::class.java)
        val other = UUID.randomUUID()
        `when`(target.uuid).thenReturn(other)
        `when`(target.name).thenReturn(Component.literal("Steve"))

        assertEquals(1, AutoPickupCommand.adminSet(source, target, false))
        assertFalse(PlayerPreferences.current.isEnabled(other))
        assertTrue(PlayerPreferences.current.isEnabled(uuid))

        AutoPickupCommand.adminSet(source, target, true)
        assertTrue(PlayerPreferences.current.isEnabled(other))
    }

    private fun sentContents(): TranslatableContents {
        @Suppress("UNCHECKED_CAST")
        val captor = ArgumentCaptor.forClass(Supplier::class.java) as ArgumentCaptor<Supplier<Component>>
        verify(source).sendSuccess(captor.capture(), org.mockito.ArgumentMatchers.eq(false))
        return captor.value.get().contents as TranslatableContents
    }

    /** Wires a real command parse for `/autopickup admin player <name> ...`: the name resolves through the server's player list. */
    private fun adminTarget(name: String): UUID {
        val target = mock(ServerPlayer::class.java)
        val id = UUID.randomUUID()
        `when`(target.uuid).thenReturn(id)
        `when`(target.name).thenReturn(Component.literal(name))
        val playerList = mock(PlayerList::class.java)
        `when`(playerList.getPlayerByName(name)).thenReturn(target)
        val server = mock(MinecraftServer::class.java)
        `when`(server.playerList).thenReturn(playerList)
        `when`(source.server).thenReturn(server)
        `when`(source.permissions()).thenReturn(PermissionSet.ALL_PERMISSIONS)
        return id
    }

    @Test
    fun `admin player off and on go through the command and change only that player`() {
        val id = adminTarget("Steve")

        assertEquals(1, dispatcher.execute("autopickup admin player Steve off", source))
        assertFalse(PlayerPreferences.current.isEnabled(id))
        assertTrue(PlayerPreferences.current.isEnabled(uuid))

        assertEquals(1, dispatcher.execute("autopickup admin player Steve on", source))
        assertTrue(PlayerPreferences.current.isEnabled(id))
    }

    @Test
    fun `admin player status reports the effective state, the player's own choice and the toggle flag`() {
        val id = adminTarget("Steve")
        PlayerPreferences.current.setEnabled(id, false)

        assertEquals(1, dispatcher.execute("autopickup admin player Steve status", source))

        val contents = sentContents()
        assertEquals("autopickupmod.command.admin.status", contents.key)
        assertEquals("Auto pickup for %s is off (own choice: off, players may toggle: true).", contents.fallback)
    }

    @Test
    fun `admin player status says on while the master switch is on and the player did not opt out`() {
        adminTarget("Steve")

        dispatcher.execute("autopickup admin player Steve status", source)

        val fallback = sentContents().fallback
        assertEquals("Auto pickup for %s is on (own choice: on, players may toggle: true).", fallback)
    }

    @Test
    fun `admin player with an unknown name fails to parse and changes nothing`() {
        adminTarget("Steve")
        val server = source.server
        `when`(server.playerList.getPlayerByName("Nobody")).thenReturn(null)

        org.junit.jupiter.api.Assertions.assertThrows(com.mojang.brigadier.exceptions.CommandSyntaxException::class.java) {
            dispatcher.execute("autopickup admin player Nobody off", source)
        }
    }

    @Test
    fun `a source without permission cannot run the admin subtree at all`() {
        adminTarget("Steve")
        `when`(source.permissions()).thenReturn(PermissionSet.NO_PERMISSIONS)

        org.junit.jupiter.api.Assertions.assertThrows(com.mojang.brigadier.exceptions.CommandSyntaxException::class.java) {
            dispatcher.execute("autopickup admin player Steve off", source)
        }
    }
}
