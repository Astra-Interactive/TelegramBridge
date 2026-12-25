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
import kotlin.test.assertSame

class LinkedNameInterceptorTest {
    private val linkedPlayerRepository = FakeLinkedPlayerRepository()
    private val interceptor = LinkedNameInterceptor(linkedPlayerRepository)

    private suspend fun link(name: String, uuid: String, discordId: Long, telegramId: Long) {
        val playerUuid = UUID.fromString(uuid)
        linkedPlayerRepository.link(
            uuid = playerUuid,
            minecraftName = name,
            account = MessengerAccount.Discord(id = discordId, name = name)
        )
        linkedPlayerRepository.link(
            uuid = playerUuid,
            minecraftName = name,
            account = MessengerAccount.Telegram(id = telegramId, username = name)
        )
    }

    private fun telegram(author: String, authorId: Long, reply: Text.Reply?): Text.Telegram {
        return Text.Telegram(author = author, text = "hi", authorId = AuthorId(authorId), reply = reply, ref = TG_REF)
    }

    private fun discord(author: String, authorId: Long, reply: Text.Reply?): Text.Discord {
        return Text.Discord(author = author, text = "hi", authorId = AuthorId(authorId), reply = reply, ref = DS_REF)
    }

    private suspend fun linkSteveAndAlex() {
        link(name = "Steve", uuid = "5e4a7f7a-0000-4000-8000-000000000002", discordId = STEVE_DS, telegramId = STEVE_TG)
        link(name = "Alex", uuid = "5e4a7f7a-0000-4000-8000-000000000003", discordId = ALEX_DS, telegramId = ALEX_TG)
    }

    @Test
    fun GIVEN_linked_telegram_author_WHEN_intercepted_THEN_author_is_their_minecraft_name(): TestResult {
        return runTest {
            linkSteveAndAlex()

            val text = interceptor.intercept(telegram(author = "s_tg", authorId = STEVE_TG, reply = null))

            assertEquals(telegram(author = "Steve", authorId = STEVE_TG, reply = null), text)
        }
    }

    @Test
    fun GIVEN_linked_discord_author_WHEN_intercepted_THEN_author_is_their_minecraft_name(): TestResult {
        return runTest {
            linkSteveAndAlex()

            val text = interceptor.intercept(discord(author = "Stevie", authorId = STEVE_DS, reply = null))

            assertEquals(discord(author = "Steve", authorId = STEVE_DS, reply = null), text)
        }
    }

    @Test
    fun GIVEN_author_who_never_linked_WHEN_intercepted_THEN_text_keeps_their_name(): TestResult {
        return runTest {
            linkSteveAndAlex()
            val original = telegram(author = "bob_tg", authorId = BOB_TG, reply = null)

            assertEquals(original, interceptor.intercept(original))
        }
    }

    @Test
    fun GIVEN_telegram_reply_to_linked_author_WHEN_intercepted_THEN_reply_names_their_minecraft_name(): TestResult {
        return runTest {
            linkSteveAndAlex()
            val reply = Text.Reply(author = "a_tg", authorId = AuthorId(ALEX_TG), text = "hello", target = null)

            val text = interceptor.intercept(telegram(author = "s_tg", authorId = STEVE_TG, reply = reply))

            assertEquals(reply.copy(author = "Alex"), text.reply)
        }
    }

    @Test
    fun GIVEN_discord_reply_to_linked_author_WHEN_intercepted_THEN_reply_names_their_minecraft_name(): TestResult {
        return runTest {
            linkSteveAndAlex()
            val reply = Text.Reply(author = "Alexa", authorId = AuthorId(ALEX_DS), text = "hello", target = null)

            val text = interceptor.intercept(discord(author = "Stevie", authorId = STEVE_DS, reply = reply))

            assertEquals(reply.copy(author = "Alex"), text.reply)
        }
    }

    @Test
    fun GIVEN_reply_without_author_id_WHEN_intercepted_THEN_reply_is_unchanged(): TestResult {
        return runTest {
            linkSteveAndAlex()
            val reply = Text.Reply(author = "Alex", authorId = null, text = "relayed from the game", target = null)

            val text = interceptor.intercept(telegram(author = "s_tg", authorId = STEVE_TG, reply = reply))

            assertEquals(reply, text.reply)
        }
    }

    @Test
    fun GIVEN_reply_to_author_who_never_linked_WHEN_intercepted_THEN_reply_is_unchanged(): TestResult {
        return runTest {
            linkSteveAndAlex()
            val reply = Text.Reply(author = "bob_tg", authorId = AuthorId(BOB_TG), text = "hello", target = null)

            val text = interceptor.intercept(telegram(author = "s_tg", authorId = STEVE_TG, reply = reply))

            assertEquals(reply, text.reply)
        }
    }

    @Test
    fun GIVEN_unreadable_database_WHEN_intercepted_THEN_names_are_unchanged(): TestResult {
        return runTest {
            linkSteveAndAlex()
            linkedPlayerRepository.findFailure = IllegalStateException("Database is locked")
            val original = telegram(
                author = "s_tg",
                authorId = STEVE_TG,
                reply = Text.Reply(author = "a_tg", authorId = AuthorId(ALEX_TG), text = "hello", target = null)
            )

            assertEquals(original, interceptor.intercept(original))
        }
    }

    @Test
    fun GIVEN_message_from_the_game_WHEN_intercepted_THEN_same_text_is_returned(): TestResult {
        return runTest {
            linkSteveAndAlex()
            val original = Text.Minecraft(
                author = "Steve",
                uuid = "5e4a7f7a-0000-4000-8000-000000000002",
                text = "hi",
                ref = MC_REF
            )

            assertSame(original, interceptor.intercept(original))
        }
    }

    private companion object {
        val MC_REF = MessageRef.Minecraft(messageId = MinecraftMessageId("mc-1"))
        val TG_REF = MessageRef.Telegram(chatId = ChatId(-1001L), messageId = TelegramMessageId(1))
        val DS_REF = MessageRef.Discord(messageId = DiscordMessageId(1L))
        const val STEVE_DS = 4242L
        const val STEVE_TG = 77L
        const val ALEX_DS = 4343L
        const val ALEX_TG = 78L
        const val BOB_TG = 79L
    }
}
