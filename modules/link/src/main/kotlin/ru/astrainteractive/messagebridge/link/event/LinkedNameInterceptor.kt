package ru.astrainteractive.messagebridge.link.event

import ru.astrainteractive.klibs.mikro.core.logging.JUtiltLogger
import ru.astrainteractive.klibs.mikro.core.logging.Logger
import ru.astrainteractive.messagebridge.link.api.LinkedPlayerRepository
import ru.astrainteractive.messagebridge.link.model.LinkedPlayer
import ru.astrainteractive.messagebridge.messenger.api.api.TextInterceptor
import ru.astrainteractive.messagebridge.messenger.api.model.Text

internal class LinkedNameInterceptor(
    private val linkedPlayerRepository: LinkedPlayerRepository
) : TextInterceptor, Logger by JUtiltLogger("MessageBridge-LinkedNameInterceptor") {
    private suspend fun linkedName(
        authorId: Long,
        findLinkedPlayer: suspend (Long) -> Result<LinkedPlayer?>
    ): String? {
        return findLinkedPlayer.invoke(authorId)
            .onFailure { t -> error(t) { "#linkedName could not read the link of $authorId" } }
            .getOrNull()
            ?.minecraftName
    }

    private suspend fun linkedReply(
        reply: Text.Reply?,
        findLinkedPlayer: suspend (Long) -> Result<LinkedPlayer?>
    ): Text.Reply? {
        val authorId = reply?.authorId ?: return reply
        val author = linkedName(authorId.value, findLinkedPlayer) ?: return reply
        return reply.copy(author = author)
    }

    override suspend fun intercept(text: Text): Text {
        return when (text) {
            is Text.Discord -> text.copy(
                author = linkedName(text.authorId.value, linkedPlayerRepository::loadByDiscordId) ?: text.author,
                reply = linkedReply(text.reply, linkedPlayerRepository::loadByDiscordId)
            )

            is Text.Telegram -> text.copy(
                author = linkedName(text.authorId.value, linkedPlayerRepository::loadByTelegramId) ?: text.author,
                reply = linkedReply(text.reply, linkedPlayerRepository::loadByTelegramId)
            )

            is Text.Minecraft -> text
        }
    }
}
