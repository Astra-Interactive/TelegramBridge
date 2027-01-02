@file:Suppress("FunctionNaming", "ExpressionBodyOnOneLine")

package ru.astrainteractive.messagebridge.link.command

import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.runTest
import ru.astrainteractive.astralibs.localization.component.LocalizableComponent
import ru.astrainteractive.astralibs.localization.component.toPlainText
import ru.astrainteractive.astralibs.localization.text.LocalizedText
import ru.astrainteractive.astralibs.testing.player.FakeOnlineKPlayer
import ru.astrainteractive.klibs.kstorage.api.asCachedKrate
import ru.astrainteractive.klibs.kstorage.api.impl.DefaultMutableKrate
import ru.astrainteractive.messagebridge.core.api.config.model.PluginTranslation
import ru.astrainteractive.messagebridge.link.code.fake.FakeLinkCodeRepository
import ru.astrainteractive.messagebridge.link.code.model.CodeUser
import ru.astrainteractive.messagebridge.link.fake.FakeLinkedPlayerRepository
import ru.astrainteractive.messagebridge.link.model.MessengerAccount
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals

class LinkCommandExecutorTest {
    private val translation = PluginTranslation()
    private val linkCodeRepository = FakeLinkCodeRepository(code = 4821)
    private val linkedPlayerRepository = FakeLinkedPlayerRepository()
    private val executor = LinkCommandExecutor(
        linkCodeRepository = linkCodeRepository,
        linkedPlayerRepository = linkedPlayerRepository,
        translationKrate = DefaultMutableKrate(factory = { translation }, loader = { null }).asCachedKrate()
    )
    private val admin = FakeOnlineKPlayer(
        uuid = UUID.fromString("5e4a7f7a-0000-4000-8000-000000000001"),
        name = "Admin"
    )
    private val steve = FakeOnlineKPlayer(
        uuid = UUID.fromString("5e4a7f7a-0000-4000-8000-000000000002"),
        name = "Steve"
    )

    private fun assertReadOnly(player: FakeOnlineKPlayer, message: LocalizableComponent) {
        assertEquals(listOf(message.toComponent(player.locale)), player.sentComponents)
    }

    @Test
    fun GIVEN_player_WHEN_links_THEN_code_is_bound_to_them_and_they_read_it(): TestResult {
        return runTest {
            executor.onIntent(LinkCommandExecutor.Intent.Link(steve))

            assertEquals(listOf(CodeUser(name = "Steve", uuid = steve.uuid)), linkCodeRepository.codeUsers)
            assertEquals(listOf(translation.link.codeCreated(4821).toPlainText()), steve.sentPlainMessages)
        }
    }

    @Test
    fun GIVEN_linked_player_WHEN_admin_asks_for_their_links_THEN_admin_reads_them(): TestResult {
        return runTest {
            linkedPlayerRepository.link(
                uuid = steve.uuid,
                minecraftName = "Steve",
                account = MessengerAccount.Discord(id = 42, name = "steve")
            )
            linkedPlayerRepository.link(
                uuid = steve.uuid,
                minecraftName = "Steve",
                account = MessengerAccount.Telegram(id = 7, username = "steve_tg")
            )

            executor.onIntent(LinkCommandExecutor.Intent.UserInfo(targetPlayerUuid = steve.uuid, sender = admin))

            assertEquals(
                listOf("DiscordID: 42; telegramUsername: steve_tg; minecraftUUID: ${steve.uuid}"),
                admin.sentPlainMessages
            )
        }
    }

    @Test
    fun GIVEN_translated_user_info_WHEN_admin_asks_for_links_THEN_admin_reads_the_translated_line(): TestResult {
        return runTest {
            val userInfoTranslation = PluginTranslation(
                link = PluginTranslation.Link(
                    userInfo = LocalizedText.shared("%minecraft_uuid% is %discord_id% and %telegram_username%")
                )
            )
            val translatedExecutor = LinkCommandExecutor(
                linkCodeRepository = linkCodeRepository,
                linkedPlayerRepository = linkedPlayerRepository,
                translationKrate = DefaultMutableKrate(factory = { userInfoTranslation }, loader = { null })
                    .asCachedKrate()
            )
            linkedPlayerRepository.link(
                uuid = steve.uuid,
                minecraftName = "Steve",
                account = MessengerAccount.Discord(id = 42, name = "steve")
            )
            linkedPlayerRepository.link(
                uuid = steve.uuid,
                minecraftName = "Steve",
                account = MessengerAccount.Telegram(id = 7, username = "steve_tg")
            )

            translatedExecutor.onIntent(
                LinkCommandExecutor.Intent.UserInfo(targetPlayerUuid = steve.uuid, sender = admin)
            )

            assertEquals(listOf("${steve.uuid} is 42 and steve_tg"), admin.sentPlainMessages)
        }
    }

    @Test
    fun GIVEN_player_without_links_WHEN_admin_asks_for_their_links_THEN_admin_reads_player_not_linked(): TestResult {
        return runTest {
            executor.onIntent(LinkCommandExecutor.Intent.UserInfo(targetPlayerUuid = steve.uuid, sender = admin))

            assertReadOnly(admin, translation.unlink.playerNotLinked)
        }
    }

    @Test
    fun GIVEN_unreadable_database_WHEN_admin_asks_for_links_THEN_unknown_error_not_player_not_linked(): TestResult {
        return runTest {
            linkedPlayerRepository.findFailure = IllegalStateException("Database is locked")

            executor.onIntent(LinkCommandExecutor.Intent.UserInfo(targetPlayerUuid = steve.uuid, sender = admin))

            assertReadOnly(admin, translation.commandError.unknownError)
        }
    }
}
