@file:Suppress("TrivialLambdaReference")

package ru.astrainteractive.messagebridge.messenger.neoforge.di

import kotlinx.coroutines.cancel
import ru.astrainteractive.astralibs.lifecycle.Lifecycle
import ru.astrainteractive.messagebridge.core.api.di.CoreModule
import ru.astrainteractive.messagebridge.messenger.api.api.BEventChannel
import ru.astrainteractive.messagebridge.messenger.neoforge.event.NeoForgeBEventConsumer
import ru.astrainteractive.messagebridge.messenger.neoforge.event.NeoForgeEvents

class NeoForgeMessengerModule(
    coreModule: CoreModule,
    bEventChannel: BEventChannel,
) {

    private val minecraftMessageController = NeoForgeBEventConsumer(
        translationKrate = coreModule.translationKrate,
        dispatchers = coreModule.dispatchers,
        platformServer = coreModule.platformServer,
        bEventReceiver = bEventChannel,
    )

    val lifecycle = Lifecycle.Lambda(onDisable = { minecraftMessageController.cancel() })

    init {
        NeoForgeEvents(
            configKrate = coreModule.configKrate,
            ioScope = coreModule.ioScope,
            bEventConsumer = bEventChannel
        )
    }
}
