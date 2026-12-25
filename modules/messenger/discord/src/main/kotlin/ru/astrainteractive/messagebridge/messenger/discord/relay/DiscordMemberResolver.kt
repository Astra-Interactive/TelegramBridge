@file:Suppress("KindImportDirection")

package ru.astrainteractive.messagebridge.messenger.discord.relay

import net.dv8tion.jda.api.entities.Member
import net.dv8tion.jda.api.entities.channel.concrete.TextChannel
import net.dv8tion.jda.api.exceptions.ErrorResponseException
import net.dv8tion.jda.api.requests.ErrorResponse
import ru.astrainteractive.klibs.mikro.core.coroutines.propagateCancellationException
import ru.astrainteractive.klibs.mikro.core.logging.JUtiltLogger
import ru.astrainteractive.klibs.mikro.core.logging.Logger
import ru.astrainteractive.klibs.mikro.core.util.tryCast
import ru.astrainteractive.messagebridge.messenger.api.discord.api.DiscordAuthorResolver
import ru.astrainteractive.messagebridge.messenger.api.discord.api.RestActionAwaiter
import ru.astrainteractive.messagebridge.messenger.api.model.Text

internal class DiscordMemberResolver(
    private val authorResolver: DiscordAuthorResolver,
    private val restActionAwaiter: RestActionAwaiter,
) : Logger by JUtiltLogger("MessageBridge-DiscordMemberResolver") {
    suspend fun resolve(channel: TextChannel, event: Text): Member? {
        val discordId = authorResolver.discordUserId(event) ?: return null
        return channel.guild.getMemberById(discordId)
            ?: runCatching { restActionAwaiter.await(channel.guild.retrieveMemberById(discordId)) }
                .propagateCancellationException()
                .onFailure { t ->
                    if (t.tryCast<ErrorResponseException>()?.errorResponse == ErrorResponse.UNKNOWN_MEMBER) {
                        info { "#resolve Discord user $discordId is not on the server: ${t.message}" }
                    } else {
                        warn { "#resolve could not fetch the member of Discord user $discordId: ${t.message}" }
                    }
                }
                .getOrNull()
    }
}
