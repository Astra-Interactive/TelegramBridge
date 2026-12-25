@file:Suppress("KindImportDirection")

package ru.astrainteractive.messagebridge.messenger.discord.message

import net.dv8tion.jda.api.entities.Message
import ru.astrainteractive.klibs.mikro.core.coroutines.propagateCancellationException
import ru.astrainteractive.klibs.mikro.core.logging.JUtiltLogger
import ru.astrainteractive.klibs.mikro.core.logging.Logger
import ru.astrainteractive.messagebridge.messenger.api.discord.api.RestActionAwaiter

internal class DiscordMessageSender(
    private val restActionAwaiter: RestActionAwaiter
) : Logger by JUtiltLogger("MessageBridge-DiscordMessageSender") {
    suspend fun reply(message: Message, text: String) {
        runCatching { restActionAwaiter.await(message.reply(text)) }
            .propagateCancellationException()
            .onFailure { t -> error(t) { "#reply could not reply to message ${message.id}" } }
    }
}
