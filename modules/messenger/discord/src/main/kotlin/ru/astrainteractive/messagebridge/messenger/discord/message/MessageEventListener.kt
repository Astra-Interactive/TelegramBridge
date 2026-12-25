package ru.astrainteractive.messagebridge.messenger.discord.message

import kotlinx.coroutines.launch
import net.dv8tion.jda.api.events.message.MessageReceivedEvent
import ru.astrainteractive.astralibs.coroutines.withTimings
import ru.astrainteractive.klibs.mikro.core.coroutines.CoroutineFeature
import ru.astrainteractive.klibs.mikro.core.logging.JUtiltLogger
import ru.astrainteractive.klibs.mikro.core.logging.Logger
import ru.astrainteractive.messagebridge.messenger.api.api.BEventConsumer
import ru.astrainteractive.messagebridge.messenger.api.api.MessageInterceptor
import ru.astrainteractive.messagebridge.messenger.api.api.intercept
import ru.astrainteractive.messagebridge.messenger.api.model.AuthorId
import ru.astrainteractive.messagebridge.messenger.api.model.DiscordMessageId
import ru.astrainteractive.messagebridge.messenger.api.model.Interception
import ru.astrainteractive.messagebridge.messenger.api.model.MessageRef
import ru.astrainteractive.messagebridge.messenger.api.model.Text
import ru.astrainteractive.messagebridge.messenger.discord.message.mapping.DiscordCommandMapper
import ru.astrainteractive.messagebridge.messenger.discord.message.mapping.DiscordMessageRelevanceMapper
import ru.astrainteractive.messagebridge.messenger.discord.message.mapping.DiscordReplyMapper
import ru.astrainteractive.messagebridge.messenger.discord.message.model.DiscordMessageRelevance

internal class MessageEventListener(
    private val relevanceMapper: DiscordMessageRelevanceMapper,
    private val commandMapper: DiscordCommandMapper,
    private val commandHandler: DiscordCommandHandler,
    private val replyMapper: DiscordReplyMapper,
    private val messageSender: DiscordMessageSender,
    private val messageInterceptors: List<MessageInterceptor<MessageReceivedEvent>>,
    private val bEventConsumer: BEventConsumer,
) : CoroutineFeature by CoroutineFeature.IO.withTimings(),
    Logger by JUtiltLogger("MessageBridge-MessageEventListener") {
    private suspend fun runInterceptors(event: MessageReceivedEvent): Interception {
        val interception = messageInterceptors.intercept(event)
        if (interception is Interception.Reply) {
            messageSender.reply(event.message, interception.text)
        }
        return interception
    }

    private suspend fun dispatchMessage(event: MessageReceivedEvent) {
        val command = commandMapper.toCommand(event.message.contentRaw)
        if (command != null) {
            commandHandler.replyToCommand(command, event)
            return
        }
        if (runInterceptors(event) != Interception.Pass) return
        bEventConsumer.consume(
            Text.Discord(
                author = event.member?.nickname ?: event.author.name,
                text = event.message.contentRaw,
                authorId = AuthorId(event.author.idLong),
                reply = replyMapper.toReply(event.message),
                ref = MessageRef.Discord(messageId = DiscordMessageId(event.message.idLong)),
            )
        )
    }

    fun onMessageReceived(event: MessageReceivedEvent) {
        when (relevanceMapper.toRelevance(event)) {
            DiscordMessageRelevance.Relevant -> launch { dispatchMessage(event) }
            DiscordMessageRelevance.PrivateMessage -> launch { runInterceptors(event) }
            DiscordMessageRelevance.WebhookMessage,
            DiscordMessageRelevance.BotAuthor,
            DiscordMessageRelevance.WrongChannel -> Unit
        }
    }
}
