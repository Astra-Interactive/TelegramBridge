package ru.astrainteractive.messagebridge.command.di

import ru.astrainteractive.astralibs.command.api.registrar.CommandRegistrarContext
import ru.astrainteractive.astralibs.command.api.registrar.registerWhenReady
import ru.astrainteractive.astralibs.command.api.reload.reloadCommand
import ru.astrainteractive.astralibs.lifecycle.Lifecycle
import ru.astrainteractive.messagebridge.command.command.SendLiteralArgumentBuilder
import ru.astrainteractive.messagebridge.core.api.di.CoreModule
import ru.astrainteractive.messagebridge.core.api.permission.model.PluginPermission
import ru.astrainteractive.messagebridge.messenger.api.api.BEventConsumer

class CommandModule(
    lifecyclePlugin: Lifecycle,
    coreModule: CoreModule,
    commandRegistrarContext: CommandRegistrarContext,
    bEventConsumer: BEventConsumer
) {
    private val nodes = listOf(
        coreModule.multiplatformCommand.reloadCommand(
            alias = "mbreload",
            permission = PluginPermission.Reload,
            lifecycle = lifecyclePlugin,
            messagesProvider = { coreModule.translationKrate.cachedValue.reload }
        ),
        SendLiteralArgumentBuilder(
            bEventConsumer = bEventConsumer,
            scope = coreModule.unconfinedScope,
            translationKrate = coreModule.translationKrate,
            multiplatformCommand = coreModule.multiplatformCommand,
            commandExceptionHandler = coreModule.commandExceptionHandler
        ).build()
    )
    val lifecycle = Lifecycle.Lambda(
        onEnable = {
            commandRegistrarContext.registerWhenReady(nodes, coreModule.unconfinedScope)
        }
    )
}
