@file:Suppress("FunctionNaming", "ExpressionBodyOnOneLine", "TrivialLambdaReference")
@file:OptIn(ExperimentalCoroutinesApi::class)

package ru.astrainteractive.messagebridge.messenger.discord.relay

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeoutOrNull
import net.dv8tion.jda.api.entities.Message
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel
import net.dv8tion.jda.api.managers.channel.concrete.TextChannelManager
import net.dv8tion.jda.api.requests.restaction.MessageCreateAction
import ru.astrainteractive.astralibs.localization.text.LocalizedText
import ru.astrainteractive.klibs.kstorage.api.asCachedKrate
import ru.astrainteractive.klibs.kstorage.api.impl.DefaultMutableKrate
import ru.astrainteractive.klibs.mikro.core.util.tryCast
import ru.astrainteractive.messagebridge.core.api.config.model.PluginConfiguration
import ru.astrainteractive.messagebridge.core.api.config.model.PluginTranslation
import ru.astrainteractive.messagebridge.messenger.api.discord.api.DiscordAuthorResolver
import ru.astrainteractive.messagebridge.messenger.api.fake.FakeBEventReceiver
import ru.astrainteractive.messagebridge.messenger.api.model.AuthorId
import ru.astrainteractive.messagebridge.messenger.api.model.ChatId
import ru.astrainteractive.messagebridge.messenger.api.model.DiscordMessageId
import ru.astrainteractive.messagebridge.messenger.api.model.MessageRef
import ru.astrainteractive.messagebridge.messenger.api.model.MinecraftMessageId
import ru.astrainteractive.messagebridge.messenger.api.model.ServerClosedBEvent
import ru.astrainteractive.messagebridge.messenger.api.model.ServerOpenBEvent
import ru.astrainteractive.messagebridge.messenger.api.model.TelegramMessageId
import ru.astrainteractive.messagebridge.messenger.api.model.Text
import ru.astrainteractive.messagebridge.messenger.discord.connection.JdaRestActionAwaiter
import ru.astrainteractive.messagebridge.messenger.discord.fake.FakeClock
import ru.astrainteractive.messagebridge.messenger.discord.fake.FakeWebhookClient
import ru.astrainteractive.messagebridge.messenger.discord.fake.JdaAnswer
import ru.astrainteractive.messagebridge.messenger.discord.fake.jdaFake
import ru.astrainteractive.messagebridge.messenger.discord.mapping.DiscordEmbedMapper
import ru.astrainteractive.messagebridge.messenger.discord.mapping.DiscordWebhookMessageMapper
import ru.astrainteractive.messagebridge.messenger.discord.model.DiscordChannel
import ru.astrainteractive.messagebridge.messenger.discord.topic.DiscordTopicUpdater
import java.util.function.Consumer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

class DiscordBEventConsumerTest {
    private val sentMessages = mutableListOf<String>()
    private val webhookClient = FakeWebhookClient()
    private val sentMessage: Message = jdaFake(emptyMap())
    private var sendAnswer = JdaAnswer { args -> args.first()?.tryCast<Consumer<Message>>()?.accept(sentMessage) }
    private val messageAction: MessageCreateAction = jdaFake(
        mapOf("queue" to JdaAnswer { args -> sendAnswer.answer(args) })
    )
    private var topicEdits = 0
    private var topicManager = JdaAnswer { _ -> throw IllegalStateException("Missing permission MANAGE_CHANNEL") }
    private val textChannel: TextChannel = jdaFake(
        mapOf(
            "sendMessage" to JdaAnswer { args ->
                sentMessages += args.first().toString()
                messageAction
            },
            "getManager" to JdaAnswer { args ->
                topicEdits += 1
                topicManager.answer(args)
            },
            "getJumpUrl" to CHANNEL_JUMP_URL,
            "toString" to "#bridge"
        )
    )
    private val configKrate = DefaultMutableKrate(factory = { PluginConfiguration() }, loader = { null })
        .asCachedKrate()
    private val relayedMessageCache = DiscordRelayedMessageCache(configKrate = configKrate)
    private val ready = DiscordChannel.Ready(textChannel = textChannel, webhookClient = webhookClient)
    private val steveMessage = Text.Minecraft(
        author = "Steve",
        uuid = "8667ba71-b85a-4004-af54-457a9734eed7",
        text = "hello",
        ref = MessageRef.Minecraft(messageId = MinecraftMessageId("mc-1"))
    )
    private val alexReply = Text.Telegram(
        author = "steve_tg",
        text = "yes",
        authorId = AuthorId(1L),
        reply = Text.Reply(
            author = "Alex",
            authorId = AuthorId(ALEX_ID),
            text = "hi",
            target = MessageRef.Discord(messageId = DiscordMessageId(DISCORD_MESSAGE_ID))
        ),
        ref = MessageRef.Telegram(chatId = ChatId(-1001L), messageId = TelegramMessageId(10))
    )
    private val translatedServerTexts = PluginTranslation(
        server = PluginTranslation.Server(
            discordStarted = LocalizedText.shared("Server is up"),
            discordStopped = LocalizedText.shared("Server is down")
        )
    )

    private fun topicManagerHeldByRateLimit(): TextChannelManager {
        lateinit var manager: TextChannelManager
        manager = jdaFake(
            mapOf(
                "setTopic" to JdaAnswer { _ -> manager },
                "timeout" to JdaAnswer { _ -> manager },
                "queue" to null
            )
        )
        return manager
    }

    private fun consumer(state: DiscordChannel): DiscordBEventConsumer = consumer(MutableStateFlow(state))

    private fun consumer(
        discordChannel: Flow<DiscordChannel>,
        translation: PluginTranslation = PluginTranslation()
    ): DiscordBEventConsumer {
        val translationKrate = DefaultMutableKrate(factory = { translation }, loader = { null }).asCachedKrate()
        return DiscordBEventConsumer(
            discordChannel = discordChannel,
            topicUpdater = DiscordTopicUpdater(
                platformServer = jdaFake(emptyMap()),
                clock = FakeClock(Instant.fromEpochSeconds(0)),
                translationKrate = translationKrate
            ),
            embedMapper = DiscordEmbedMapper(translationKrate),
            textRelay = DiscordTextRelay(
                memberResolver = DiscordMemberResolver(DiscordAuthorResolver { _ -> null }, JdaRestActionAwaiter()),
                webhookMessageMapper = DiscordWebhookMessageMapper(configKrate, translationKrate),
                relayedMessageCache = relayedMessageCache
            ),
            translationKrate = translationKrate,
            bEventReceiver = FakeBEventReceiver(emptyFlow()),
            restActionAwaiter = JdaRestActionAwaiter()
        )
    }

    @Test
    fun GIVEN_discord_not_configured_WHEN_server_closed_is_consumed_THEN_it_returns_at_once(): TestResult {
        return runTest {
            consumer(DiscordChannel.Disabled).consume(ServerClosedBEvent)

            assertEquals(Duration.ZERO, currentTime.milliseconds)
            assertTrue(sentMessages.isEmpty())
        }
    }

    @Test
    fun GIVEN_discord_failed_WHEN_chat_message_is_consumed_THEN_it_is_skipped_at_once(): TestResult {
        return runTest {
            consumer(DiscordChannel.Failed).consume(steveMessage)

            assertEquals(Duration.ZERO, currentTime.milliseconds)
            assertTrue(webhookClient.sent.isEmpty())
        }
    }

    @Test
    fun GIVEN_discord_connecting_WHEN_event_is_consumed_THEN_it_is_skipped_after_thirty_seconds(): TestResult {
        return runTest {
            consumer(DiscordChannel.Connecting).consume(ServerClosedBEvent)

            assertEquals(CONNECTING_TIMEOUT, currentTime.milliseconds)
            assertTrue(sentMessages.isEmpty())
        }
    }

    @Test
    fun GIVEN_discord_connecting_WHEN_it_gets_ready_within_the_wait_THEN_the_event_is_sent(): TestResult {
        return runTest {
            val state = MutableStateFlow<DiscordChannel>(DiscordChannel.Connecting)
            val delivery = launch { consumer(state).consume(ServerClosedBEvent) }
            advanceTimeBy(CONNECTING_TIMEOUT / 2)

            state.value = ready
            runCurrent()

            assertTrue(delivery.isCompleted)
            assertEquals(listOf(SERVER_CLOSED_MESSAGE), sentMessages)
        }
    }

    @Test
    fun GIVEN_ready_discord_WHEN_server_closed_is_consumed_THEN_stop_message_is_sent_topic_untouched(): TestResult {
        return runTest {
            consumer(ready).consume(ServerClosedBEvent)

            assertEquals(listOf(SERVER_CLOSED_MESSAGE), sentMessages)
            assertEquals(0, topicEdits)
        }
    }

    @Test
    fun GIVEN_ready_discord_WHEN_minecraft_chat_message_is_consumed_THEN_webhook_sends_it_as_the_player(): TestResult {
        return runTest {
            consumer(ready).consume(steveMessage)

            val message = webhookClient.sent.single()
            assertEquals("[MC] Steve", message.username)
            assertEquals("hello", message.content)
            assertTrue(sentMessages.isEmpty())
        }
    }

    @Test
    fun GIVEN_ready_discord_WHEN_chat_message_is_sent_THEN_it_is_remembered_under_the_webhook_message_id(): TestResult {
        return runTest {
            consumer(ready).consume(steveMessage)

            assertEquals<Text?>(steveMessage, relayedMessageCache.find(messageId = 1L))
        }
    }

    @Test
    fun GIVEN_telegram_reply_to_a_discord_message_WHEN_consumed_THEN_the_subtext_links_to_that_message(): TestResult {
        return runTest {
            consumer(ready).consume(alexReply)

            val message = webhookClient.sent.single()
            assertEquals("[TG] steve_tg", message.username)
            assertEquals("-# ↪ [Alex]($CHANNEL_JUMP_URL/$DISCORD_MESSAGE_ID): hi\nyes", message.content)
        }
    }

    @Test
    fun GIVEN_telegram_reply_to_relayed_minecraft_message_WHEN_consumed_THEN_subtext_links_to_the_copy(): TestResult {
        return runTest {
            val consumer = consumer(ready)
            consumer.consume(steveMessage)

            consumer.consume(alexReply.copy(reply = alexReply.reply?.copy(target = steveMessage.ref)))

            assertEquals("-# ↪ [Alex]($CHANNEL_JUMP_URL/1): hi\nyes", webhookClient.sent.last().content)
        }
    }

    @Test
    fun GIVEN_telegram_reply_to_a_message_discord_never_saw_WHEN_consumed_THEN_the_subtext_has_no_link(): TestResult {
        return runTest {
            val unknown = MessageRef.Minecraft(messageId = MinecraftMessageId("relayed-before-restart"))

            consumer(ready).consume(alexReply.copy(reply = alexReply.reply?.copy(target = unknown)))

            assertEquals("-# ↪ Alex: hi\nyes", webhookClient.sent.single().content)
        }
    }

    @Test
    fun GIVEN_webhook_that_fails_WHEN_chat_message_is_consumed_THEN_consume_returns(): TestResult {
        return runTest {
            webhookClient.failure = IllegalStateException("429: You are being rate limited")

            consumer(ready).consume(steveMessage)

            assertEquals(1, webhookClient.sent.size)
        }
    }

    @Test
    fun GIVEN_jda_cancels_send_WHEN_server_closed_is_consumed_THEN_consume_returns_caller_stays_active(): TestResult {
        return runTest {
            sendAnswer = JdaAnswer { args ->
                args[1]
                    ?.tryCast<Consumer<Throwable>>()
                    ?.accept(CancellationException("RestAction has been cancelled"))
            }

            consumer(ready).consume(ServerClosedBEvent)

            assertTrue(isActive)
        }
    }

    @Test
    fun GIVEN_chat_message_of_only_at_signs_WHEN_consumed_THEN_consume_returns_and_nothing_is_sent(): TestResult {
        return runTest {
            consumer(ready).consume(steveMessage.copy(text = "@@"))

            assertTrue(webhookClient.sent.isEmpty())
        }
    }

    @Test
    fun GIVEN_discord_connecting_WHEN_consumed_within_shutdown_timeout_THEN_it_gives_up(): TestResult {
        return runTest {
            val consumed = withTimeoutOrNull(SHUTDOWN_TIMEOUT) {
                consumer(DiscordChannel.Connecting).consume(ServerClosedBEvent)
            }

            assertNull(consumed)
            assertEquals(SHUTDOWN_TIMEOUT, currentTime.milliseconds)
        }
    }

    @Test
    fun GIVEN_discord_never_answering_WHEN_consumed_within_shutdown_timeout_THEN_it_gives_up(): TestResult {
        return runTest {
            sendAnswer = JdaAnswer { _ -> null }

            val consumed = withTimeoutOrNull(SHUTDOWN_TIMEOUT) { consumer(ready).consume(ServerClosedBEvent) }

            assertNull(consumed)
            assertEquals(SHUTDOWN_TIMEOUT, currentTime.milliseconds)
        }
    }

    @Test
    fun GIVEN_ready_discord_WHEN_message_from_discord_is_consumed_THEN_it_is_not_sent_back(): TestResult {
        return runTest {
            val discordMessage = Text.Discord(
                author = "Stevie",
                text = "hi",
                authorId = AuthorId(1L),
                reply = null,
                ref = MessageRef.Discord(messageId = DiscordMessageId(1L))
            )

            consumer(ready).consume(discordMessage)

            assertTrue(sentMessages.isEmpty())
            assertTrue(webhookClient.sent.isEmpty())
        }
    }

    @Test
    fun GIVEN_bot_that_cannot_edit_topic_WHEN_server_open_is_consumed_THEN_start_message_is_still_sent(): TestResult {
        return runTest {
            consumer(ready).consume(ServerOpenBEvent)

            assertEquals(listOf(SERVER_OPEN_MESSAGE), sentMessages)
        }
    }

    @Test
    fun GIVEN_topic_edit_held_by_rate_limit_WHEN_server_open_is_consumed_THEN_start_message_is_sent(): TestResult {
        return runTest {
            val manager = topicManagerHeldByRateLimit()
            topicManager = JdaAnswer { _ -> manager }

            consumer(ready).consume(ServerOpenBEvent)

            assertEquals(listOf(SERVER_OPEN_MESSAGE), sentMessages)
            assertEquals(Duration.ZERO, currentTime.milliseconds)
        }
    }

    @Test
    fun GIVEN_translated_server_texts_WHEN_server_open_is_consumed_THEN_translated_start_message_is_sent(): TestResult {
        return runTest {
            consumer(MutableStateFlow(ready), translatedServerTexts).consume(ServerOpenBEvent)

            assertEquals(listOf("Server is up"), sentMessages)
        }
    }

    @Test
    fun GIVEN_translated_server_texts_WHEN_server_closed_is_consumed_THEN_translated_stop_is_sent(): TestResult {
        return runTest {
            consumer(MutableStateFlow(ready), translatedServerTexts).consume(ServerClosedBEvent)

            assertEquals(listOf("Server is down"), sentMessages)
        }
    }

    private companion object {
        const val ALEX_ID = 43L
        const val DISCORD_MESSAGE_ID = 55L
        const val CHANNEL_JUMP_URL = "https://discord.com/channels/1/2"
        const val SERVER_OPEN_MESSAGE = "✅ **The server has started**"
        const val SERVER_CLOSED_MESSAGE = "🛑 **The server has stopped**"
        val CONNECTING_TIMEOUT = 30.seconds
        val SHUTDOWN_TIMEOUT = 5.seconds
    }
}
