@file:Suppress("FunctionNaming", "ArgumentPerLine", "ExpressionBodyOnOneLine")

package ru.astrainteractive.messagebridge.messenger.telegram.message.mapping

import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.runTest
import org.telegram.telegrambots.meta.api.objects.TextQuote
import org.telegram.telegrambots.meta.api.objects.User
import org.telegram.telegrambots.meta.api.objects.chat.Chat
import org.telegram.telegrambots.meta.api.objects.forum.ForumTopicCreated
import org.telegram.telegrambots.meta.api.objects.message.Message
import ru.astrainteractive.klibs.kstorage.api.asCachedKrate
import ru.astrainteractive.klibs.kstorage.api.impl.DefaultMutableKrate
import ru.astrainteractive.messagebridge.core.api.config.model.PluginConfiguration
import ru.astrainteractive.messagebridge.core.api.config.model.PluginTranslation
import ru.astrainteractive.messagebridge.messenger.api.model.AuthorId
import ru.astrainteractive.messagebridge.messenger.api.model.ChatId
import ru.astrainteractive.messagebridge.messenger.api.model.MessageRef
import ru.astrainteractive.messagebridge.messenger.api.model.MinecraftMessageId
import ru.astrainteractive.messagebridge.messenger.api.model.TelegramMessageId
import ru.astrainteractive.messagebridge.messenger.api.model.Text
import ru.astrainteractive.messagebridge.messenger.telegram.relay.memory.TelegramRelayedMessageCache
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TelegramReplyMapperTest {
    private val config = PluginConfiguration(
        tgConfig = PluginConfiguration.TelegramConfig(
            token = "$BOT_ID:token",
            chatID = "$CHAT_ID",
            topicID = "$TOPIC_ID"
        )
    )
    private val configKrate = DefaultMutableKrate(factory = { config }, loader = { null }).asCachedKrate()
    private val translationKrate = DefaultMutableKrate(factory = { PluginTranslation() }, loader = { null })
        .asCachedKrate()
    private val relayedMessageCache = TelegramRelayedMessageCache(configKrate = configKrate)
    private val mapper = TelegramReplyMapper(
        configKrate = configKrate,
        translationKrate = translationKrate,
        authorMapper = TelegramAuthorMapper(translationKrate = translationKrate),
        relayedMessageCache = relayedMessageCache
    )
    private val steve = User(STEVE_ID, "Steve", false).apply { userName = "steve_tg" }
    private val bot = User(BOT_ID, "MessageBridge", true).apply { userName = "MessageBridgeBot" }

    private fun message(
        id: Int,
        from: User?,
        text: String? = null,
        replyTo: Message? = null
    ): Message = Message().apply {
        messageId = id
        chat = Chat(CHAT_ID, "supergroup")
        this.from = from
        this.text = text
        replyToMessage = replyTo
    }

    private fun replyTo(replied: Message): Message {
        val alex = User(ALEX_ID, "Alex", false)
        return message(id = 100, from = alex, text = "hi", replyTo = replied)
    }

    @Test
    fun GIVEN_message_that_replies_to_nothing_WHEN_mapped_THEN_returns_null(): TestResult {
        return runTest {
            assertNull(mapper.toReply(message(id = 100, from = steve, text = "hi")))
        }
    }

    @Test
    fun GIVEN_reply_to_user_WHEN_mapped_THEN_reply_names_user_and_text(): TestResult {
        return runTest {
            val replied = message(id = 10, from = steve, text = "hello")

            val reply = mapper.toReply(replyTo(replied))

            assertEquals(
                Text.Reply(author = "steve_tg", authorId = AuthorId(STEVE_ID), text = "hello", target = REPLIED_REF),
                reply
            )
        }
    }

    @Test
    fun GIVEN_reply_to_photo_with_caption_WHEN_mapped_THEN_text_is_caption(): TestResult {
        return runTest {
            val replied = message(id = 10, from = steve).apply { caption = "my base" }

            val reply = mapper.toReply(replyTo(replied))

            assertEquals("my base", reply?.text)
        }
    }

    @Test
    fun GIVEN_reply_to_media_without_caption_WHEN_mapped_THEN_text_is_empty(): TestResult {
        return runTest {
            val replied = message(id = 10, from = steve)

            val reply = mapper.toReply(replyTo(replied))

            assertEquals("", reply?.text)
        }
    }

    @Test
    fun GIVEN_reply_that_quotes_part_of_message_WHEN_mapped_THEN_text_is_quote(): TestResult {
        return runTest {
            val replied = message(id = 10, from = steve, text = "hello, meet me at spawn")
            val textQuote = TextQuote()
            textQuote.text = "at spawn"
            val message = replyTo(replied)
            message.quote = textQuote

            val reply = mapper.toReply(message)

            assertEquals(
                Text.Reply(author = "steve_tg", authorId = AuthorId(STEVE_ID), text = "at spawn", target = REPLIED_REF),
                reply
            )
        }
    }

    @Test
    fun GIVEN_reply_to_message_bot_relayed_WHEN_mapped_THEN_reply_names_player_who_wrote_it(): TestResult {
        return runTest {
            val relayed = Text.Minecraft(
                author = "Steve",
                uuid = "8667ba71-b85a-4004-af54-457a9734eed7",
                text = "hello",
                ref = RELAYED_REF
            )
            relayedMessageCache.remember(chatId = CHAT_ID, messageId = 10, text = relayed)
            val replied = message(id = 10, from = bot, text = "[MC] Steve:\nhello")

            val reply = mapper.toReply(replyTo(replied))

            assertEquals(Text.Reply(author = "Steve", authorId = null, text = "hello", target = RELAYED_REF), reply)
        }
    }

    @Test
    fun GIVEN_reply_to_bot_message_relayed_before_restart_WHEN_mapped_THEN_reply_is_labelled_server(): TestResult {
        return runTest {
            val replied = message(id = 10, from = bot, text = "[MC] Steve:\nhello")

            val reply = mapper.toReply(replyTo(replied))

            assertEquals(
                Text.Reply(author = "[server]", authorId = null, text = "[MC] Steve:\nhello", target = REPLIED_REF),
                reply
            )
        }
    }

    @Test
    fun GIVEN_reply_to_message_of_another_bot_WHEN_mapped_THEN_reply_names_that_bot(): TestResult {
        return runTest {
            val otherBot = User(OTHER_BOT_ID, "Helper", true).apply { userName = "HelperBot" }
            val replied = message(id = 10, from = otherBot, text = "pong")

            val reply = mapper.toReply(replyTo(replied))

            assertEquals(
                Text.Reply(
                    author = "HelperBot",
                    authorId = AuthorId(OTHER_BOT_ID),
                    text = "pong",
                    target = REPLIED_REF
                ),
                reply
            )
        }
    }

    @Test
    fun GIVEN_message_from_another_chat_WHEN_reply_to_same_id_is_mapped_THEN_reply_names_its_author(): TestResult {
        return runTest {
            val relayed = Text.Minecraft(
                author = "Steve",
                uuid = "8667ba71-b85a-4004-af54-457a9734eed7",
                text = "hello",
                ref = RELAYED_REF
            )
            relayedMessageCache.remember(chatId = OTHER_CHAT_ID, messageId = 10, text = relayed)
            val replied = message(id = 10, from = steve, text = "different")

            val reply = mapper.toReply(replyTo(replied))

            assertEquals(
                Text.Reply(
                    author = "steve_tg",
                    authorId = AuthorId(STEVE_ID),
                    text = "different",
                    target = REPLIED_REF
                ),
                reply
            )
        }
    }

    @Test
    fun GIVEN_message_in_forum_topic_WHEN_mapped_THEN_topic_start_is_not_a_reply(): TestResult {
        return runTest {
            val topicStart = message(id = 50, from = steve).apply { forumTopicCreated = ForumTopicCreated() }

            assertNull(mapper.toReply(replyTo(topicStart)))
        }
    }

    @Test
    fun GIVEN_message_under_configured_topic_message_WHEN_mapped_THEN_topic_message_is_not_a_reply(): TestResult {
        return runTest {
            val topicMessage = message(id = TOPIC_ID, from = steve, text = "Minecraft chat")

            assertNull(mapper.toReply(replyTo(topicMessage)))
        }
    }

    @Test
    fun GIVEN_reply_to_message_without_author_WHEN_mapped_THEN_returns_null(): TestResult {
        return runTest {
            val replied = message(id = 10, from = null, text = "hello")

            assertNull(mapper.toReply(replyTo(replied)))
        }
    }

    private companion object {
        val REPLIED_REF = MessageRef.Telegram(chatId = ChatId(CHAT_ID), messageId = TelegramMessageId(10))
        val RELAYED_REF = MessageRef.Minecraft(messageId = MinecraftMessageId("mc-1"))
        const val CHAT_ID = -1001L
        const val OTHER_CHAT_ID = -1002L
        const val TOPIC_ID = 7
        const val STEVE_ID = 42L
        const val ALEX_ID = 43L
        const val BOT_ID = 99L
        const val OTHER_BOT_ID = 98L
    }
}
