@file:Suppress("RootModuleConstruction")

package ru.astrainteractive.messagebridge.di

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import ru.astrainteractive.astralibs.command.api.brigadier.command.MultiplatformCommand
import ru.astrainteractive.astralibs.command.api.brigadier.command.PaperMultiplatformCommands
import ru.astrainteractive.astralibs.command.api.registrar.PaperCommandRegistrarContext
import ru.astrainteractive.astralibs.coroutines.DefaultBukkitDispatchers
import ru.astrainteractive.astralibs.lifecycle.Lifecycle
import ru.astrainteractive.astralibs.lifecycle.LifecyclePlugin
import ru.astrainteractive.astralibs.lifecycle.asLifecycle
import ru.astrainteractive.astralibs.server.bridge.BukkitPlatformServer
import ru.astrainteractive.astralibs.server.permission.LuckPermsProvider
import ru.astrainteractive.klibs.mikro.core.logging.JUtiltLogger
import ru.astrainteractive.klibs.mikro.core.logging.Logger
import ru.astrainteractive.messagebridge.command.di.CommandModule
import ru.astrainteractive.messagebridge.core.api.di.CoreModule
import ru.astrainteractive.messagebridge.core.bukkit.di.BukkitCoreModule
import ru.astrainteractive.messagebridge.integration.luckperms.di.LuckPermsModule
import ru.astrainteractive.messagebridge.link.di.LinkModule
import ru.astrainteractive.messagebridge.messenger.api.api.BEventChannel
import ru.astrainteractive.messagebridge.messenger.api.discord.model.DiscordMemberLeave
import ru.astrainteractive.messagebridge.messenger.api.memory.InMemoryBEventChannel
import ru.astrainteractive.messagebridge.messenger.api.model.ServerClosedBEvent
import ru.astrainteractive.messagebridge.messenger.api.model.ServerOpenBEvent
import ru.astrainteractive.messagebridge.messenger.bukkit.di.BukkitMessengerModule
import ru.astrainteractive.messagebridge.messenger.discord.di.JdaMessengerModule
import ru.astrainteractive.messagebridge.messenger.discord.di.JdaRestModule
import ru.astrainteractive.messagebridge.messenger.telegram.di.TelegramMessengerModule
import kotlin.time.Duration.Companion.seconds

internal class RootModule(
    plugin: LifecyclePlugin
) : Logger by JUtiltLogger("MessageBridge-RootModule") {

    val bukkitCoreModule = BukkitCoreModule(plugin)

    val coreModule = CoreModule(
        dataFolder = bukkitCoreModule.plugin.dataFolder,
        dispatchers = DefaultBukkitDispatchers(bukkitCoreModule.plugin),
        platformServer = BukkitPlatformServer(),
        multiplatformCommand = MultiplatformCommand(PaperMultiplatformCommands()),
        commandRegistrarContextFactory = { mainScope ->
            PaperCommandRegistrarContext(mainScope = mainScope, plugin = plugin)
        }
    )

    private val bEventChannel: BEventChannel = InMemoryBEventChannel()

    private val discordMemberLeaves = Channel<DiscordMemberLeave>(Channel.UNLIMITED)

    private val jdaRestModule = JdaRestModule()

    private val luckPermsModule = LuckPermsModule(coreModule, LuckPermsProvider.Default)

    val linkModule = LinkModule(
        coreModule = coreModule,
        addLinkRole = luckPermsModule.linkRoleRepository::addLinkRole,
        removeLinkedRole = luckPermsModule.linkRoleRepository::removeLinkedRole,
        memberLeaves = discordMemberLeaves.receiveAsFlow(),
        restActionAwaiter = jdaRestModule.restActionAwaiter
    )

    val bukkitMessengerModule = BukkitMessengerModule(
        coreModule = coreModule,
        bukkitCoreModule = bukkitCoreModule,
        bEventChannel = bEventChannel,
        textInterceptors = listOf(linkModule.linkedNameInterceptor)
    )

    val jdaMessengerModule = JdaMessengerModule(
        coreModule = coreModule,
        bEventChannel = bEventChannel,
        messageInterceptors = listOf(linkModule.discordLinkInterceptor),
        authorResolver = linkModule.discordAuthorResolver,
        memberLeaves = discordMemberLeaves,
        roleChanges = linkModule.discordRoleChanges,
        jdaRestModule = jdaRestModule
    )

    val telegramMessengerModule = TelegramMessengerModule(
        coreModule = coreModule,
        bEventChannel = bEventChannel,
        messageInterceptors = listOf(linkModule.telegramLinkInterceptor)
    )

    val commandModule by lazy {
        CommandModule(
            coreModule = coreModule,
            lifecyclePlugin = plugin,
            commandRegistrarContext = coreModule.commandRegistrarContext,
            bEventConsumer = bEventChannel
        )
    }

    private val modulesLifecycle: Lifecycle by lazy {
        listOf(
            coreModule.lifecycle,
            bukkitMessengerModule.lifecycle,
            jdaMessengerModule.lifecycle,
            telegramMessengerModule.lifecycle,
            linkModule.lifecycle,
            commandModule.lifecycle
        ).asLifecycle(logger = this)
    }

    val lifecycle = Lifecycle.Lambda(
        onEnable = {
            coreModule.ioScope.launch {
                bEventChannel.consume(ServerOpenBEvent)
            }
            modulesLifecycle.onEnable()
        },
        onReload = {
            modulesLifecycle.onReload()
        },
        onDisable = {
            @Suppress("RunBlockingOutsideBoundary")
            runBlocking {
                withTimeoutOrNull(SERVER_CLOSED_TIMEOUT) {
                    listOf(telegramMessengerModule.bEventConsumer, jdaMessengerModule.bEventConsumer)
                        .map { consumer -> coreModule.ioScope.launch { consumer.consume(ServerClosedBEvent) } }
                        .joinAll()
                } ?: warn { "#onDisable messengers did not consume $ServerClosedBEvent within $SERVER_CLOSED_TIMEOUT" }
            }
            modulesLifecycle.onDisable()
        }
    )

    private companion object {
        val SERVER_CLOSED_TIMEOUT = 5.seconds
    }
}
