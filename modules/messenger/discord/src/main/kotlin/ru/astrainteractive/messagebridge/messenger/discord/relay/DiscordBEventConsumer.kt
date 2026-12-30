@file:Suppress("KindImportDirection", "ArgumentPerLine")

package ru.astrainteractive.messagebridge.messenger.discord.relay

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.withTimeoutOrNull
import ru.astrainteractive.astralibs.coroutines.withTimings
import ru.astrainteractive.klibs.kstorage.api.CachedKrate
import ru.astrainteractive.klibs.kstorage.api.getValue
import ru.astrainteractive.klibs.mikro.core.coroutines.CoroutineFeature
import ru.astrainteractive.klibs.mikro.core.coroutines.propagateCancellationException
import ru.astrainteractive.klibs.mikro.core.logging.JUtiltLogger
import ru.astrainteractive.klibs.mikro.core.logging.Logger
import ru.astrainteractive.klibs.mikro.core.util.tryCast
import ru.astrainteractive.messagebridge.core.api.config.model.PluginTranslation
import ru.astrainteractive.messagebridge.core.api.util.toMessengerText
import ru.astrainteractive.messagebridge.messenger.api.api.BEventConsumer
import ru.astrainteractive.messagebridge.messenger.api.api.BEventReceiver
import ru.astrainteractive.messagebridge.messenger.api.discord.api.RestActionAwaiter
import ru.astrainteractive.messagebridge.messenger.api.model.AnnouncementBEvent
import ru.astrainteractive.messagebridge.messenger.api.model.BEvent
import ru.astrainteractive.messagebridge.messenger.api.model.MessageFrom
import ru.astrainteractive.messagebridge.messenger.api.model.PlayerDeathBEvent
import ru.astrainteractive.messagebridge.messenger.api.model.PlayerJoinedBEvent
import ru.astrainteractive.messagebridge.messenger.api.model.PlayerLeaveBEvent
import ru.astrainteractive.messagebridge.messenger.api.model.ServerClosedBEvent
import ru.astrainteractive.messagebridge.messenger.api.model.ServerOpenBEvent
import ru.astrainteractive.messagebridge.messenger.api.model.Text
import ru.astrainteractive.messagebridge.messenger.discord.mapping.DiscordEmbedMapper
import ru.astrainteractive.messagebridge.messenger.discord.model.DiscordChannel
import ru.astrainteractive.messagebridge.messenger.discord.topic.DiscordTopicUpdater
import kotlin.time.Duration.Companion.seconds

internal class DiscordBEventConsumer(
    private val discordChannel: Flow<DiscordChannel>,
    private val topicUpdater: DiscordTopicUpdater,
    private val embedMapper: DiscordEmbedMapper,
    private val textRelay: DiscordTextRelay,
    translationKrate: CachedKrate<PluginTranslation>,
    private val bEventReceiver: BEventReceiver,
    private val restActionAwaiter: RestActionAwaiter,
) : BEventConsumer,
    CoroutineFeature by CoroutineFeature.IO.withTimings(),
    Logger by JUtiltLogger("MessageBridge-DiscordBEventConsumer") {
    private val translation by translationKrate

    override suspend fun consume(bEvent: BEvent) {
        if (bEvent.from == MessageFrom.DISCORD) return
        if (bEvent is AnnouncementBEvent && MessageFrom.DISCORD !in bEvent.recipients) return
        val channel = withTimeoutOrNull(CONNECTING_TIMEOUT) {
            discordChannel.first { state -> state != DiscordChannel.Connecting }
        }
        val ready = channel?.tryCast<DiscordChannel.Ready>() ?: run {
            if (bEvent is AnnouncementBEvent) {
                warn { "#consume Discord is not ready, skipped $bEvent" }
            } else {
                verbose { "#consume Discord is not ready, skipped $bEvent" }
            }
            return
        }
        val textChannel = ready.textChannel
        runCatching {
            when (bEvent) {
                is PlayerDeathBEvent -> {
                    restActionAwaiter.await(textChannel.sendMessageEmbeds(embedMapper.toEmbed(bEvent)))
                }

                is PlayerJoinedBEvent -> {
                    topicUpdater.updateOnlineCount(textChannel)
                    restActionAwaiter.await(textChannel.sendMessageEmbeds(embedMapper.toEmbed(bEvent)))
                }

                is PlayerLeaveBEvent -> {
                    topicUpdater.updateOnlineCount(textChannel)
                    restActionAwaiter.await(textChannel.sendMessageEmbeds(embedMapper.toEmbed(bEvent)))
                }

                is Text -> textRelay.relay(bEvent, textChannel, ready.webhookClient)
                is AnnouncementBEvent -> {
                    val plainText = bEvent.text.replace(URL_OR_MARKDOWN_REGEX) { match ->
                        if (match.value.startsWith("http")) match.value else "\\${match.value}"
                    }
                    restActionAwaiter.await(textChannel.sendMessage(plainText).setAllowedMentions(emptyList()))
                }

                ServerClosedBEvent -> {
                    val stoppedText = translation.server.discordStopped.toMessengerText()
                    restActionAwaiter.await(textChannel.sendMessage(stoppedText))
                }

                ServerOpenBEvent -> {
                    topicUpdater.setStarting(textChannel)
                    val startedText = translation.server.discordStarted.toMessengerText()
                    restActionAwaiter.await(textChannel.sendMessage(startedText))
                }
            }
        }
            .propagateCancellationException()
            .onFailure { t -> error(t) { "#consume could not send $bEvent" } }
    }

    init {
        bEventReceiver
            .receiveAsFlow()
            .onEach { bEvent -> verbose { "#init receive event $bEvent" } }
            .onEach(::consume)
            .launchIn(this)
    }

    private companion object {
        val CONNECTING_TIMEOUT = 30.seconds
        val URL_OR_MARKDOWN_REGEX = Regex("""https?://\S+|[\\*_~`|<\[\]]|^[#>-]""", RegexOption.MULTILINE)
    }
}
