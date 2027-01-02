package ru.astrainteractive.messagebridge.core.api.di

import kotlinx.coroutines.CoroutineScope
import ru.astrainteractive.astralibs.command.api.brigadier.command.MultiplatformCommand
import ru.astrainteractive.astralibs.command.api.exception.CommandExceptionHandler
import ru.astrainteractive.astralibs.command.api.exception.DefaultCommandExceptionHandler
import ru.astrainteractive.astralibs.command.api.registrar.CommandRegistrarContext
import ru.astrainteractive.astralibs.coroutines.CoroutineScopes
import ru.astrainteractive.astralibs.coroutines.DefaultCoroutineScopes
import ru.astrainteractive.astralibs.lifecycle.Lifecycle
import ru.astrainteractive.astralibs.lifecycle.compositeLifecycle
import ru.astrainteractive.astralibs.server.bridge.PlatformServer
import ru.astrainteractive.astralibs.util.YamlStringFormat
import ru.astrainteractive.astralibs.util.parseOrWriteIntoDefault
import ru.astrainteractive.klibs.kstorage.api.asStateFlowKrate
import ru.astrainteractive.klibs.kstorage.api.impl.DefaultMutableKrate
import ru.astrainteractive.klibs.mikro.core.dispatchers.KotlinDispatchers
import ru.astrainteractive.klibs.mikro.core.logging.JUtiltLogger
import ru.astrainteractive.messagebridge.core.api.config.model.PluginConfiguration
import ru.astrainteractive.messagebridge.core.api.config.model.PluginTranslation
import java.io.File
import kotlin.time.Clock

class CoreModule(
    val dataFolder: File,
    val dispatchers: KotlinDispatchers,
    val platformServer: PlatformServer,
    multiplatformCommand: MultiplatformCommand,
    commandRegistrarContextFactory: CommandRegistrarContextFactory
) {
    fun interface CommandRegistrarContextFactory {
        operator fun invoke(mainScope: CoroutineScope): CommandRegistrarContext
    }

    private val coroutineScopes: CoroutineScopes = DefaultCoroutineScopes(
        dispatchers = dispatchers,
        logger = JUtiltLogger("MessageBridge-CoroutineScopes")
    )

    val ioScope: CoroutineScope = coroutineScopes.ioScope

    val mainScope: CoroutineScope
        get() = coroutineScopes.mainScope

    val unconfinedScope: CoroutineScope = coroutineScopes.unconfinedScope

    val commandRegistrarContext = commandRegistrarContextFactory.invoke(unconfinedScope)

    val clock: Clock = Clock.System

    val yamlStringFormat: YamlStringFormat = YamlStringFormat()

    val configKrate = DefaultMutableKrate(
        factory = ::PluginConfiguration,
        loader = {
            yamlStringFormat.parseOrWriteIntoDefault(
                file = dataFolder.resolve("config.yml"),
                logger = JUtiltLogger("MessageBridge-config"),
                default = ::PluginConfiguration
            )
        }
    ).asStateFlowKrate()

    val translationKrate = DefaultMutableKrate(
        factory = ::PluginTranslation,
        loader = {
            yamlStringFormat.parseOrWriteIntoDefault(
                file = dataFolder.resolve("translations.yml"),
                logger = JUtiltLogger("MessageBridge-translations"),
                default = ::PluginTranslation
            )
        }
    ).asStateFlowKrate()

    val commandExceptionHandler: CommandExceptionHandler = DefaultCommandExceptionHandler(
        multiplatformCommand = multiplatformCommand,
        messagesProvider = { translationKrate.cachedValue.commandError },
        logger = JUtiltLogger("MessageBridge-CommandExceptionHandler")
    )

    val multiplatformCommand: MultiplatformCommand = multiplatformCommand.withFailureHandler(
        commandExceptionHandler::onFailure
    )

    val lifecycle: Lifecycle = compositeLifecycle(
        Lifecycle.Lambda(
            onReload = {
                configKrate.getValue()
                translationKrate.getValue()
            }
        ),
        coroutineScopes
    )
}
