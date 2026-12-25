@file:Suppress("ArgumentPerLine")

package ru.astrainteractive.messagebridge.messenger.discord.message.mapping

import net.dv8tion.jda.api.entities.Message
import net.dv8tion.jda.api.entities.MessageType
import ru.astrainteractive.klibs.kstorage.api.CachedKrate
import ru.astrainteractive.klibs.kstorage.api.getValue
import ru.astrainteractive.messagebridge.core.api.config.model.PluginTranslation
import ru.astrainteractive.messagebridge.core.api.util.toMessengerText
import ru.astrainteractive.messagebridge.messenger.api.model.AuthorId
import ru.astrainteractive.messagebridge.messenger.api.model.DiscordMessageId
import ru.astrainteractive.messagebridge.messenger.api.model.MessageFrom
import ru.astrainteractive.messagebridge.messenger.api.model.MessageRef
import ru.astrainteractive.messagebridge.messenger.api.model.Text
import ru.astrainteractive.messagebridge.messenger.discord.relay.DiscordRelayedMessageCache

internal class DiscordReplyMapper(
    translationKrate: CachedKrate<PluginTranslation>,
    private val relayedMessageCache: DiscordRelayedMessageCache,
) {
    private val translation by translationKrate
    private val sourceTagRegex = MessageFrom.entries
        .joinToString(separator = "|", prefix = "^\\[(", postfix = ")] ") { from -> Regex.escape(from.short) }
        .toRegex()

    private fun String.withoutReplyHeader(): String {
        val lines = lines()
        if (lines.size < 2 || !lines.first().startsWith(SUBTEXT_PREFIX)) return this
        return lines.drop(1).joinToString("\n")
    }

    private suspend fun relayedReply(replied: Message): Text.Reply {
        val relayed = relayedMessageCache.find(replied.idLong)
        if (relayed != null) {
            return Text.Reply(
                author = relayed.author,
                authorId = null,
                text = relayed.text,
                target = relayed.ref
            )
        }
        return Text.Reply(
            author = replied.author.name.replaceFirst(sourceTagRegex, ""),
            authorId = null,
            text = replied.contentRaw.withoutReplyHeader(),
            target = null
        )
    }

    suspend fun toReply(message: Message): Text.Reply? {
        if (message.type != MessageType.INLINE_REPLY) return null
        val replied = message.referencedMessage ?: return null
        return when {
            replied.isWebhookMessage -> relayedReply(replied)
            replied.author.idLong == replied.jda.selfUser.idLong -> Text.Reply(
                author = translation.chat.replyServer.toMessengerText(),
                authorId = null,
                text = replied.embeds.firstOrNull()?.author?.name ?: replied.contentRaw,
                target = null
            )

            else -> Text.Reply(
                author = replied.member?.nickname ?: replied.author.name,
                authorId = AuthorId(replied.author.idLong),
                text = replied.contentRaw,
                target = MessageRef.Discord(messageId = DiscordMessageId(replied.idLong))
            )
        }
    }

    private companion object {
        const val SUBTEXT_PREFIX = "-# "
    }
}
