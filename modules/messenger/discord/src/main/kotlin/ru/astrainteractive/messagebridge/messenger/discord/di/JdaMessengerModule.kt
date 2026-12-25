@file:Suppress("TrivialLambdaReference")

package ru.astrainteractive.messagebridge.messenger.discord.di

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.SendChannel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.job
import net.dv8tion.jda.api.events.message.MessageReceivedEvent
import net.dv8tion.jda.api.hooks.InterfacedEventManager
import ru.astrainteractive.astralibs.lifecycle.Lifecycle
import ru.astrainteractive.messagebridge.core.api.di.CoreModule
import ru.astrainteractive.messagebridge.messenger.api.api.BEventChannel
import ru.astrainteractive.messagebridge.messenger.api.api.BEventConsumer
import ru.astrainteractive.messagebridge.messenger.api.api.MessageInterceptor
import ru.astrainteractive.messagebridge.messenger.api.discord.api.DiscordAuthorResolver
import ru.astrainteractive.messagebridge.messenger.api.discord.model.DiscordMemberLeave
import ru.astrainteractive.messagebridge.messenger.api.discord.model.DiscordRoleChange
import ru.astrainteractive.messagebridge.messenger.discord.connection.DiscordChannelConnector
import ru.astrainteractive.messagebridge.messenger.discord.connection.DiscordChannelProvider
import ru.astrainteractive.messagebridge.messenger.discord.connection.DiscordWebhookConnector
import ru.astrainteractive.messagebridge.messenger.discord.connection.JdaSessionConnector
import ru.astrainteractive.messagebridge.messenger.discord.listener.DiscordEvents
import ru.astrainteractive.messagebridge.messenger.discord.mapping.DiscordEmbedMapper
import ru.astrainteractive.messagebridge.messenger.discord.mapping.DiscordWebhookMessageMapper
import ru.astrainteractive.messagebridge.messenger.discord.message.DiscordCommandHandler
import ru.astrainteractive.messagebridge.messenger.discord.message.DiscordMessageSender
import ru.astrainteractive.messagebridge.messenger.discord.message.MessageEventListener
import ru.astrainteractive.messagebridge.messenger.discord.message.mapping.DiscordCommandMapper
import ru.astrainteractive.messagebridge.messenger.discord.message.mapping.DiscordMessageRelevanceMapper
import ru.astrainteractive.messagebridge.messenger.discord.message.mapping.DiscordReplyMapper
import ru.astrainteractive.messagebridge.messenger.discord.relay.DiscordBEventConsumer
import ru.astrainteractive.messagebridge.messenger.discord.relay.DiscordMemberResolver
import ru.astrainteractive.messagebridge.messenger.discord.relay.DiscordRelayedMessageCache
import ru.astrainteractive.messagebridge.messenger.discord.relay.DiscordTextRelay
import ru.astrainteractive.messagebridge.messenger.discord.role.DiscordRoleUpdater
import ru.astrainteractive.messagebridge.messenger.discord.topic.DiscordTopicUpdater
import ru.astrainteractive.messagebridge.messenger.discord.util.openOkHttpClient

class JdaMessengerModule(
    coreModule: CoreModule,
    bEventChannel: BEventChannel,
    messageInterceptors: List<MessageInterceptor<MessageReceivedEvent>>,
    authorResolver: DiscordAuthorResolver,
    memberLeaves: SendChannel<DiscordMemberLeave>,
    roleChanges: Flow<DiscordRoleChange>,
    jdaRestModule: JdaRestModule
) {
    private val relevanceMapper = DiscordMessageRelevanceMapper(configKrate = coreModule.configKrate)

    private val commandMapper = DiscordCommandMapper()

    private val messageSender = DiscordMessageSender(jdaRestModule.restActionAwaiter)

    private val relayedMessageCache = DiscordRelayedMessageCache(configKrate = coreModule.configKrate)

    private val commandHandler = DiscordCommandHandler(
        messageSender = messageSender,
        platformServer = coreModule.platformServer,
        translationKrate = coreModule.translationKrate,
    )

    private val messageEventListener = MessageEventListener(
        relevanceMapper = relevanceMapper,
        commandMapper = commandMapper,
        commandHandler = commandHandler,
        replyMapper = DiscordReplyMapper(
            translationKrate = coreModule.translationKrate,
            relayedMessageCache = relayedMessageCache,
        ),
        messageSender = messageSender,
        messageInterceptors = messageInterceptors,
        bEventConsumer = bEventChannel,
    )

    private val moduleIoScope = coreModule.ioScope.coroutineContext.job
        .let(::SupervisorJob)
        .let(coreModule.ioScope.coroutineContext::plus)
        .let(::CoroutineScope)

    private val jdaEventManager = InterfacedEventManager()

    private val okHttpClientFlow = coreModule.configKrate.cachedStateFlow
        .map { pluginConfiguration -> pluginConfiguration.jdaConfig.proxy }
        .distinctUntilChanged()
        .flatMapLatest { proxy -> proxy.openOkHttpClient() }
        .shareIn(
            scope = coreModule.ioScope,
            started = SharingStarted.Lazily,
            replay = 1
        )

    private val jdaSessionConnector = JdaSessionConnector(
        okHttpClientFlow = okHttpClientFlow,
        eventManager = jdaEventManager,
    )

    private val discordChannelConnector = DiscordChannelConnector(
        webhookConnector = DiscordWebhookConnector(jdaRestModule.restActionAwaiter)
    )

    private val channelProvider = DiscordChannelProvider(
        jdaConfigFlow = coreModule.configKrate.cachedStateFlow
            .map { pluginConfiguration -> pluginConfiguration.jdaConfig },
        connect = { config ->
            jdaSessionConnector.connect(config)
                .flatMapLatest { jda -> discordChannelConnector.connect(jda, config.channelId.value) }
        },
        scope = coreModule.ioScope,
    )

    private val discordMessageController = DiscordBEventConsumer(
        discordChannel = channelProvider.channel,
        topicUpdater = DiscordTopicUpdater(
            platformServer = coreModule.platformServer,
            clock = coreModule.clock,
            translationKrate = coreModule.translationKrate,
        ),
        embedMapper = DiscordEmbedMapper(coreModule.translationKrate),
        textRelay = DiscordTextRelay(
            memberResolver = DiscordMemberResolver(authorResolver, jdaRestModule.restActionAwaiter),
            webhookMessageMapper = DiscordWebhookMessageMapper(coreModule.configKrate, coreModule.translationKrate),
            relayedMessageCache = relayedMessageCache,
        ),
        translationKrate = coreModule.translationKrate,
        bEventReceiver = bEventChannel,
        restActionAwaiter = jdaRestModule.restActionAwaiter,
    )

    private val roleUpdater = DiscordRoleUpdater(
        discordChannel = channelProvider.channel,
        roleChanges = roleChanges,
        restActionAwaiter = jdaRestModule.restActionAwaiter
    )

    val bEventConsumer: BEventConsumer = discordMessageController

    val lifecycle = Lifecycle.Lambda(
        onDisable = {
            moduleIoScope.cancel()
            discordMessageController.cancel()
            messageEventListener.cancel()
            roleUpdater.cancel()
        }
    )

    init {
        DiscordEvents(
            eventManager = jdaEventManager,
            messageEventListener = messageEventListener,
            memberLeaves = memberLeaves,
            ioScope = moduleIoScope,
        )
    }
}
