@file:Suppress("FunctionNaming", "ArgumentPerLine", "ExpressionBodyOnOneLine")

package ru.astrainteractive.messagebridge.link.event

import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.runTest
import ru.astrainteractive.messagebridge.link.fake.FakeLinkedPlayerRepository
import ru.astrainteractive.messagebridge.link.model.MessengerAccount
import ru.astrainteractive.messagebridge.messenger.api.model.AuthorId
import ru.astrainteractive.messagebridge.messenger.api.model.ChatId
import ru.astrainteractive.messagebridge.messenger.api.model.DiscordMessageId
import ru.astrainteractive.messagebridge.messenger.api.model.MessageRef
import ru.astrainteractive.messagebridge.messenger.api.model.MinecraftMessageId
import ru.astrainteractive.messagebridge.messenger.api.model.TelegramMessageId
import ru.astrainteractive.messagebridge.messenger.api.model.Text
import java.util.UUID
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class LinkedDiscordAuthorResolverTest {
    private val linkedPlayerRepository = FakeLinkedPlayerRepository()
    private val resolver = LinkedDiscordAuthorResolver(linkedPlayerRepository)
    private val steveUuid = UUID.fromString("5e4a7f7a-0000-4000-8000-000000000002")
    private val discordAccount = MessengerAccount.Discord(id = DISCORD_ID, name = "Stevie")
    private val telegramAccount = MessengerAccount.Telegram(id = TELEGRAM_ID, username = "steve_tg")

    private suspend fun linkSteve(discordAccount: MessengerAccount.Discord?) {
        linkedPlayerRepository.link(uuid = steveUuid, minecraftName = "Steve", account = telegramAccount)
        discordAccount?.let { account ->
            linkedPlayerRepository.link(uuid = steveUuid, minecraftName = "Steve", account = account)
        }
    }

    @Test
    fun GIVEN_player_linked_to_discord_WHEN_their_game_message_is_resolved_THEN_returns_their_discord_id(): TestResult {
        return runTest {
            linkSteve(discordAccount)

            val discordId = resolver.discordUserId(
                Text.Minecraft(author = "Steve", uuid = "$steveUuid", text = "hi", ref = MC_REF)
            )

            assertEquals(DISCORD_ID, discordId)
        }
    }

    @Test
    fun GIVEN_telegram_author_linked_to_discord_WHEN_resolved_THEN_returns_discord_id(): TestResult {
        return runTest {
            linkSteve(discordAccount)

            val discordId = resolver.discordUserId(
                Text.Telegram(
                    author = "steve_tg",
                    text = "hi",
                    authorId = AuthorId(TELEGRAM_ID),
                    reply = null,
                    ref = TG_REF
                )
            )

            assertEquals(DISCORD_ID, discordId)
        }
    }

    @Test
    fun GIVEN_linked_discord_author_WHEN_resolved_THEN_returns_their_own_discord_id(): TestResult {
        return runTest {
            linkSteve(discordAccount)

            val discordId = resolver.discordUserId(
                Text.Discord(
                    author = "Stevie",
                    text = "hi",
                    authorId = AuthorId(DISCORD_ID),
                    reply = null,
                    ref = DS_REF
                )
            )

            assertEquals(DISCORD_ID, discordId)
        }
    }

    @Test
    fun GIVEN_telegram_author_linked_without_discord_WHEN_resolved_THEN_returns_null(): TestResult {
        return runTest {
            linkSteve(discordAccount = null)

            val discordId = resolver.discordUserId(
                Text.Telegram(
                    author = "steve_tg",
                    text = "hi",
                    authorId = AuthorId(TELEGRAM_ID),
                    reply = null,
                    ref = TG_REF
                )
            )

            assertNull(discordId)
        }
    }

    @Test
    fun GIVEN_author_who_never_linked_WHEN_resolved_THEN_returns_null(): TestResult {
        return runTest {
            val discordId = resolver.discordUserId(
                Text.Telegram(
                    author = "alex_tg",
                    text = "hi",
                    authorId = AuthorId(OTHER_TELEGRAM_ID),
                    reply = null,
                    ref = TG_REF
                )
            )

            assertNull(discordId)
        }
    }

    @Test
    fun GIVEN_unreadable_database_WHEN_game_message_is_resolved_THEN_returns_null(): TestResult {
        return runTest {
            linkSteve(discordAccount)
            linkedPlayerRepository.findFailure = IllegalStateException("Database is locked")

            val discordId = resolver.discordUserId(
                Text.Minecraft(author = "Steve", uuid = "$steveUuid", text = "hi", ref = MC_REF)
            )

            assertNull(discordId)
        }
    }

    private companion object {
        val MC_REF = MessageRef.Minecraft(messageId = MinecraftMessageId("mc-1"))
        val TG_REF = MessageRef.Telegram(chatId = ChatId(-1001L), messageId = TelegramMessageId(1))
        val DS_REF = MessageRef.Discord(messageId = DiscordMessageId(1L))
        const val DISCORD_ID = 4242L
        const val TELEGRAM_ID = 77L
        const val OTHER_TELEGRAM_ID = 78L
    }
}
