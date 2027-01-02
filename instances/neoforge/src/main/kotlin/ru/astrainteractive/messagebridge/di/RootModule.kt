@file:Suppress("RootModuleConstruction")

package ru.astrainteractive.messagebridge.di

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import net.neoforged.fml.loading.FMLPaths
import ru.astrainteractive.astralibs.command.api.brigadier.command.MultiplatformCommand
import ru.astrainteractive.astralibs.command.brigadier.command.MinecraftMultiplatformCommands
import ru.astrainteractive.astralibs.command.registrar.NeoForgeCommandRegistrarContext
import ru.astrainteractive.astralibs.coroutines.MinecraftDispatchers
import ru.astrainteractive.astralibs.lifecycle.ForgeLifecycleServer
import ru.astrainteractive.astralibs.lifecycle.Lifecycle
import ru.astrainteractive.astralibs.lifecycle.asLifecycle
import ru.astrainteractive.astralibs.server.bridge.MinecraftPlatformServer
import ru.astrainteractive.astralibs.server.permission.LuckPermsProvider
import ru.astrainteractive.klibs.mikro.core.logging.JUtiltLogger
import ru.astrainteractive.klibs.mikro.core.logging.Logger
import ru.astrainteractive.messagebridge.command.di.CommandModule
import ru.astrainteractive.messagebridge.core.api.di.CoreModule
import ru.astrainteractive.messagebridge.integration.luckperms.di.LuckPermsModule
import ru.astrainteractive.messagebridge.link.di.LinkModule
import ru.astrainteractive.messagebridge.messenger.api.api.BEventChannel
import ru.astrainteractive.messagebridge.messenger.api.discord.model.DiscordMemberLeave
import ru.astrainteractive.messagebridge.messenger.api.memory.InMemoryBEventChannel
import ru.astrainteractive.messagebridge.messenger.api.model.ServerClosedBEvent
import ru.astrainteractive.messagebridge.messenger.api.model.ServerOpenBEvent
import ru.astrainteractive.messagebridge.messenger.discord.di.JdaMessengerModule
import ru.astrainteractive.messagebridge.messenger.discord.di.JdaRestModule
import ru.astrainteractive.messagebridge.messenger.neoforge.di.NeoForgeMessengerModule
import ru.astrainteractive.messagebridge.messenger.telegram.di.TelegramMessengerModule
import java.io.File
import kotlin.time.Duration.Companion.seconds

internal class RootModule(
    forgeLifecycleServer: ForgeLifecycleServer
) : Logger by JUtiltLogger("MessageBridge-RootModule") {
    val coreModule = CoreModule(
        dataFolder = FMLPaths.CONFIGDIR.get()
            .resolve("MessageBridge")
            .toAbsolutePath()
            .toFile()
            .also(File::mkdirs),
        dispatchers = MinecraftDispatchers(),
        platformServer = MinecraftPlatformServer,
        multiplatformCommand = MultiplatformCommand(MinecraftMultiplatformCommands()),
        commandRegistrarContextFactory = ::NeoForgeCommandRegistrarContext
    )

    private val bEventChannel: BEventChannel = InMemoryBEventChannel()

    private val discordMemberLeaves = Channel<DiscordMemberLeave>(Channel.UNLIMITED)

    private val jdaRestModule = JdaRestModule()

    private val luckPermsModule by lazy {
        LuckPermsModule(coreModule, LuckPermsProvider.Default)
    }

    val linkModule by lazy {
        LinkModule(
            coreModule = coreModule,
            addLinkRole = luckPermsModule.linkRoleRepository::addLinkRole,
            removeLinkedRole = luckPermsModule.linkRoleRepository::removeLinkedRole,
            memberLeaves = discordMemberLeaves.receiveAsFlow(),
            restActionAwaiter = jdaRestModule.restActionAwaiter
        )
    }

    val neoForgeMessengerModule by lazy {
        NeoForgeMessengerModule(coreModule = coreModule, bEventChannel = bEventChannel)
    }
    val commandModule by lazy {
        CommandModule(
            coreModule = coreModule,
            lifecyclePlugin = forgeLifecycleServer,
            commandRegistrarContext = coreModule.commandRegistrarContext,
            bEventConsumer = bEventChannel
        )
    }

    val jdaEventModule by lazy {
        JdaMessengerModule(
            coreModule = coreModule,
            bEventChannel = bEventChannel,
            messageInterceptors = listOf(linkModule.discordLinkInterceptor),
            authorResolver = linkModule.discordAuthorResolver,
            memberLeaves = discordMemberLeaves,
            roleChanges = linkModule.discordRoleChanges,
            jdaRestModule = jdaRestModule
        )
    }

    val tgEventModule by lazy {
        TelegramMessengerModule(
            coreModule = coreModule,
            bEventChannel = bEventChannel,
            messageInterceptors = listOf(linkModule.telegramLinkInterceptor)
        )
    }

    private val modulesLifecycle: Lifecycle by lazy {
        listOf(
            coreModule.lifecycle,
            linkModule.lifecycle,
            commandModule.lifecycle,
            jdaEventModule.lifecycle,
            tgEventModule.lifecycle,
            neoForgeMessengerModule.lifecycle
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
                    listOf(tgEventModule.bEventConsumer, jdaEventModule.bEventConsumer)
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
