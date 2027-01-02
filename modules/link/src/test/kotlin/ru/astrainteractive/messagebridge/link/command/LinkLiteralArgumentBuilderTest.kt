@file:Suppress("FunctionNaming")

package ru.astrainteractive.messagebridge.link.command

import com.mojang.brigadier.CommandDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import ru.astrainteractive.astralibs.command.api.brigadier.command.MultiplatformCommand
import ru.astrainteractive.astralibs.command.api.brigadier.sender.KPlayerKCommandSender
import ru.astrainteractive.astralibs.localization.component.toPlainText
import ru.astrainteractive.astralibs.testing.command.FakeMultiplatformCommands
import ru.astrainteractive.astralibs.testing.player.FakeOnlineKPlayer
import ru.astrainteractive.astralibs.testing.server.FakePlatformServer
import ru.astrainteractive.klibs.kstorage.api.asCachedKrate
import ru.astrainteractive.klibs.kstorage.api.impl.DefaultMutableKrate
import ru.astrainteractive.messagebridge.core.api.command.fake.FakeCommandExceptionHandler
import ru.astrainteractive.messagebridge.core.api.config.model.PluginTranslation
import ru.astrainteractive.messagebridge.link.code.fake.FakeLinkCodeRepository
import ru.astrainteractive.messagebridge.link.fake.FakeLinkedPlayerRepository
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

class LinkLiteralArgumentBuilderTest {
    private val translation = PluginTranslation()
    private val translationKrate = DefaultMutableKrate(factory = { translation }, loader = { null }).asCachedKrate()
    private val steve = FakeOnlineKPlayer(
        uuid = UUID.fromString("5e4a7f7a-0000-4000-8000-000000000002"),
        name = "Steve"
    )
    private val commandExceptionHandler = FakeCommandExceptionHandler()
    private val multiplatformCommand = MultiplatformCommand(
        FakeMultiplatformCommands { KPlayerKCommandSender(steve) }
    ).withFailureHandler(commandExceptionHandler::onFailure)

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)

    private fun executeAsSteve(input: String, linkCodeRepository: FakeLinkCodeRepository) {
        val builder = LinkLiteralArgumentBuilder(
            executor = LinkCommandExecutor(
                linkCodeRepository = linkCodeRepository,
                linkedPlayerRepository = FakeLinkedPlayerRepository(),
                translationKrate = translationKrate
            ),
            ioScope = ioScope,
            multiplatformCommand = multiplatformCommand,
            platformServer = FakePlatformServer(onlinePlayers = listOf(steve)),
            commandExceptionHandler = commandExceptionHandler
        )
        val dispatcher = CommandDispatcher<Any>()
        dispatcher.register(builder.build())
        dispatcher.execute(input, Any())
    }

    @Test
    fun GIVEN_player_WHEN_runs_link_THEN_reads_the_created_code() {
        executeAsSteve(input = "link", linkCodeRepository = FakeLinkCodeRepository(code = 4821))

        assertEquals(listOf(translation.link.codeCreated(4821).toPlainText()), steve.sentPlainMessages)
    }

    @Test
    fun GIVEN_code_service_that_breaks_WHEN_player_runs_link_THEN_the_failure_goes_to_the_exception_handler() {
        val brokenCodeRepository = FakeLinkCodeRepository(
            code = 4821,
            failure = IllegalStateException("Code storage is full")
        )

        executeAsSteve(input = "link", linkCodeRepository = brokenCodeRepository)

        assertEquals(listOf("Code storage is full"), commandExceptionHandler.failures.map(Throwable::message))
    }

    @Test
    fun GIVEN_player_without_links_WHEN_someone_asks_for_their_links_THEN_reads_player_not_linked() {
        executeAsSteve(input = "link Steve", linkCodeRepository = FakeLinkCodeRepository(code = 4821))

        assertEquals(listOf(translation.unlink.playerNotLinked.toComponent(steve.locale)), steve.sentComponents)
    }
}
