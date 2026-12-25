@file:Suppress("ExplicitInvoke")

package ru.astrainteractive.messagebridge.link.command

import net.dv8tion.jda.api.entities.Member
import net.dv8tion.jda.api.entities.channel.ChannelType
import net.dv8tion.jda.api.events.message.MessageReceivedEvent
import net.dv8tion.jda.api.exceptions.ErrorResponseException
import net.dv8tion.jda.api.requests.ErrorResponse
import ru.astrainteractive.klibs.kstorage.api.CachedKrate
import ru.astrainteractive.klibs.kstorage.api.getValue
import ru.astrainteractive.klibs.mikro.core.coroutines.propagateCancellationException
import ru.astrainteractive.klibs.mikro.core.logging.JUtiltLogger
import ru.astrainteractive.klibs.mikro.core.logging.Logger
import ru.astrainteractive.klibs.mikro.core.util.tryCast
import ru.astrainteractive.messagebridge.core.api.config.model.PluginConfiguration
import ru.astrainteractive.messagebridge.core.api.config.model.PluginTranslation
import ru.astrainteractive.messagebridge.core.api.util.toMessengerText
import ru.astrainteractive.messagebridge.link.code.model.CodeUser
import ru.astrainteractive.messagebridge.link.model.BridgeChannelNotFoundError
import ru.astrainteractive.messagebridge.link.model.LinkResponse
import ru.astrainteractive.messagebridge.link.model.MessengerAccount
import ru.astrainteractive.messagebridge.link.usecase.GrantLinkedDiscordRoleUseCase
import ru.astrainteractive.messagebridge.link.usecase.LinkAccountUseCase
import ru.astrainteractive.messagebridge.link.util.asMessage
import ru.astrainteractive.messagebridge.link.util.toLinkCode
import ru.astrainteractive.messagebridge.messenger.api.api.MessageInterceptor
import ru.astrainteractive.messagebridge.messenger.api.discord.api.RestActionAwaiter
import ru.astrainteractive.messagebridge.messenger.api.model.Interception
import kotlin.Result.Companion.success

internal class DiscordLinkInterceptor(
    private val linkAccountUseCase: LinkAccountUseCase,
    private val grantLinkedDiscordRoleUseCase: GrantLinkedDiscordRoleUseCase,
    configKrate: CachedKrate<PluginConfiguration>,
    translationKrate: CachedKrate<PluginTranslation>,
    private val restActionAwaiter: RestActionAwaiter
) : MessageInterceptor<MessageReceivedEvent>, Logger by JUtiltLogger("MessageBridge-DiscordLinkInterceptor") {
    private val config by configKrate
    private val translation by translationKrate

    private fun linkCode(event: MessageReceivedEvent): Int? {
        val contentRaw = event.message.contentRaw
        if (event.channelType == ChannelType.PRIVATE) return contentRaw.toIntOrNull() ?: CodeUser.INVALID_LINK_CODE
        return contentRaw.toLinkCode()
    }

    private suspend fun bridgeMemberOf(event: MessageReceivedEvent): Result<Member?> {
        event.member?.let { member -> return Result.success(member) }
        val channelId = config.jdaConfig.channelId.value
        val guild = event.jda
            .getTextChannelById(channelId)
            ?.guild
            ?: return Result.failure(BridgeChannelNotFoundError(channelId))
        return runCatching { restActionAwaiter.await(guild.retrieveMemberById(event.author.idLong)) }
            .propagateCancellationException()
            .fold(
                onSuccess = ::success,
                onFailure = { t ->
                    if (t.tryCast<ErrorResponseException>()?.errorResponse == ErrorResponse.UNKNOWN_MEMBER) {
                        info { "#bridgeMemberOf ${event.author.idLong} is not on the server: ${t.message}" }
                        Result.success(null)
                    } else {
                        Result.failure(t)
                    }
                }
            )
    }

    override suspend fun intercept(event: MessageReceivedEvent): Interception {
        val code = linkCode(event) ?: return Interception.Pass
        val member = bridgeMemberOf(event).getOrElse { t ->
            error { "#intercept could not check that ${event.author.idLong} is on the server: ${t.message}" }
            return Interception.Reply(translation.link.unknownError.toMessengerText())
        }
        if (member == null) return Interception.Reply(translation.link.notServerMember.toMessengerText())
        val account = MessengerAccount.Discord(id = event.author.idLong, name = member.effectiveName)
        val response = linkAccountUseCase(code, account)
        if (response == LinkResponse.Linked) {
            grantLinkedDiscordRoleUseCase(account.id)
        }
        return Interception.Reply(response.asMessage(translation.link).toMessengerText())
    }
}
