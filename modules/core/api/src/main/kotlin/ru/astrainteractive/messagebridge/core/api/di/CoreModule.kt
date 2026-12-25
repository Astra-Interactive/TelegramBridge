@file:Suppress("ExpressionBodyOnOneLine")

package ru.astrainteractive.messagebridge.core.api.di

import com.charleskorn.kaml.Yaml
import com.charleskorn.kaml.YamlConfiguration
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import ru.astrainteractive.astralibs.command.api.brigadier.command.MultiplatformCommand
import ru.astrainteractive.astralibs.command.api.registrar.CommandRegistrarContext
import ru.astrainteractive.astralibs.coroutines.withTimings
import ru.astrainteractive.astralibs.lifecycle.Lifecycle
import ru.astrainteractive.astralibs.server.bridge.PlatformServer
import ru.astrainteractive.astralibs.util.parseOrWriteIntoDefault
import ru.astrainteractive.klibs.kstorage.api.asStateFlowKrate
import ru.astrainteractive.klibs.kstorage.api.impl.DefaultMutableKrate
import ru.astrainteractive.klibs.mikro.core.coroutines.CoroutineFeature
import ru.astrainteractive.klibs.mikro.core.dispatchers.KotlinDispatchers
import ru.astrainteractive.klibs.mikro.core.logging.JUtiltLogger
import ru.astrainteractive.messagebridge.core.api.command.api.CommandExceptionHandler
import ru.astrainteractive.messagebridge.core.api.command.error.TranslationCommandExceptionHandler
import ru.astrainteractive.messagebridge.core.api.config.model.PluginConfiguration
import ru.astrainteractive.messagebridge.core.api.config.model.PluginTranslation
import java.io.File
import kotlin.time.Clock

class CoreModule(
    val dataFolder: File,
    val dispatchers: KotlinDispatchers,
    val platformServer: PlatformServer,
    val multiplatformCommand: MultiplatformCommand,
    commandRegistrarContextFactory: CommandRegistrarContextFactory
) {
    fun interface CommandRegistrarContextFactory {
        operator fun invoke(mainScope: CoroutineScope): CommandRegistrarContext
    }

    val ioScope = CoroutineFeature
        .Default(dispatchers.IO + SupervisorJob() + buildCoroutineExceptionHandler())
        .withTimings()

    val mainScope: CoroutineScope by lazy {
        CoroutineFeature
            .Default(dispatchers.Main + SupervisorJob() + buildCoroutineExceptionHandler())
            .withTimings()
    }

    val unconfinedScope = CoroutineFeature
        .Default(dispatchers.Unconfined + SupervisorJob() + buildCoroutineExceptionHandler())
        .withTimings()
    val commandRegistrarContext = commandRegistrarContextFactory.invoke(unconfinedScope)

    val clock: Clock = Clock.System

    val configuration: YamlConfiguration = Yaml.default.configuration.copy(encodeDefaults = true, strictMode = false)
    val yaml: Yaml = Yaml(serializersModule = Yaml.default.serializersModule, configuration = configuration)
    val yamlStringFormat = yaml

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

    val commandExceptionHandler: CommandExceptionHandler = TranslationCommandExceptionHandler(
        multiplatformCommand = multiplatformCommand,
        translationKrate = translationKrate
    )

    val lifecycle = Lifecycle.Lambda(
        onReload = {
            configKrate.getValue()
            translationKrate.getValue()
        },
        onDisable = {
            ioScope.cancel()
            mainScope.cancel()
            unconfinedScope.cancel()
        }
    )

    private fun buildCoroutineExceptionHandler() = CoroutineExceptionHandler { _, t ->
        val logger = JUtiltLogger("MessageBridge-CoroutineExceptionHandler")
        logger.error(t) { "Error happened inside global coroutine scope!" }
    }
}
