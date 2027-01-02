@file:Suppress("FunctionNaming", "ExpressionBodyOnOneLine")

package ru.astrainteractive.messagebridge.link.command

import com.mojang.brigadier.CommandDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.runTest
import ru.astrainteractive.astralibs.command.api.brigadier.command.MultiplatformCommand
import ru.astrainteractive.astralibs.command.api.brigadier.sender.KPlayerKCommandSender
import ru.astrainteractive.astralibs.testing.command.FakeMultiplatformCommands
import ru.astrainteractive.astralibs.testing.player.FakeOnlineKPlayer
import ru.astrainteractive.astralibs.testing.server.FakePlatformServer
import ru.astrainteractive.klibs.kstorage.api.asCachedKrate
import ru.astrainteractive.klibs.kstorage.api.impl.DefaultMutableKrate
import ru.astrainteractive.messagebridge.core.api.command.fake.FakeCommandExceptionHandler
import ru.astrainteractive.messagebridge.core.api.config.model.PluginConfiguration
import ru.astrainteractive.messagebridge.core.api.config.model.PluginTranslation
import ru.astrainteractive.messagebridge.link.fake.FakeLinkRoleRepository
import ru.astrainteractive.messagebridge.link.fake.FakeLinkedPlayerRepository
import ru.astrainteractive.messagebridge.link.model.LinkPermission
import ru.astrainteractive.messagebridge.link.model.MessengerAccount
import ru.astrainteractive.messagebridge.link.usecase.RevokeLinkedDiscordRoleUseCase
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class UnlinkLiteralArgumentBuilderTest {
    private val translation = PluginTranslation()
    private val translationKrate = DefaultMutableKrate(factory = { translation }, loader = { null }).asCachedKrate()
    private val linkedPlayerRepository = FakeLinkedPlayerRepository()
    private val linkRoleRepository = FakeLinkRoleRepository()
    private val revokeLinkedDiscordRoleUseCase = RevokeLinkedDiscordRoleUseCase(
        configKrate = DefaultMutableKrate(factory = { PluginConfiguration() }, loader = { null }).asCachedKrate(),
        roleChanges = Channel(Channel.UNLIMITED)
    )
    private val admin = FakeOnlineKPlayer(
        uuid = UUID.fromString("5e4a7f7a-0000-4000-8000-000000000001"),
        name = "Admin",
        grantedPermissions = setOf(LinkPermission.UnlinkPlayer.value)
    )
    private val steve = FakeOnlineKPlayer(
        uuid = UUID.fromString("5e4a7f7a-0000-4000-8000-000000000002"),
        name = "Steve"
    )

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    private suspend fun linkSteve() {
        linkedPlayerRepository.link(
            uuid = steve.uuid,
            minecraftName = "Steve",
            account = MessengerAccount.Discord(id = 42, name = "Stevie")
        )
    }

    private fun execute(input: String, sender: FakeOnlineKPlayer) {
        val exceptionHandler = FakeCommandExceptionHandler()
        val multiplatformCommand = MultiplatformCommand(
            FakeMultiplatformCommands { KPlayerKCommandSender(sender) }
        ).withFailureHandler(exceptionHandler::onFailure)
        val builder = UnlinkLiteralArgumentBuilder(
            executor = UnlinkCommandExecutor(
                linkedPlayerRepository = linkedPlayerRepository,
                linkRoleRepository = linkRoleRepository,
                revokeLinkedDiscordRoleUseCase = revokeLinkedDiscordRoleUseCase,
                translationKrate = translationKrate
            ),
            ioScope = ioScope,
            multiplatformCommand = multiplatformCommand,
            platformServer = FakePlatformServer(onlinePlayers = listOf(admin, steve)),
            commandExceptionHandler = exceptionHandler
        )
        val dispatcher = CommandDispatcher<Any>()
        dispatcher.register(builder.build())
        dispatcher.execute(input, Any())
    }

    @Test
    fun GIVEN_linked_player_WHEN_runs_unlink_THEN_link_is_removed_and_reads_success(): TestResult {
        return runTest {
            linkSteve()

            execute(input = "unlink", sender = steve)

            assertTrue(linkedPlayerRepository.linkedPlayers.isEmpty())
            assertEquals(listOf(translation.unlink.success.toComponent(steve.locale)), steve.sentComponents)
        }
    }

    @Test
    fun GIVEN_admin_WHEN_unlinks_a_linked_player_THEN_link_is_removed_and_admin_reads_player_success(): TestResult {
        return runTest {
            linkSteve()

            execute(input = "unlink Steve", sender = admin)

            assertTrue(linkedPlayerRepository.linkedPlayers.isEmpty())
            assertEquals(listOf(translation.unlink.playerSuccess.toComponent(admin.locale)), admin.sentComponents)
        }
    }
}
