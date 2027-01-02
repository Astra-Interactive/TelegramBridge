@file:Suppress("TrivialLambdaReference")

package ru.astrainteractive.messagebridge.messenger.forge.di

import kotlinx.coroutines.cancel
import ru.astrainteractive.astralibs.lifecycle.Lifecycle
import ru.astrainteractive.messagebridge.core.api.di.CoreModule
import ru.astrainteractive.messagebridge.messenger.api.api.BEventChannel
import ru.astrainteractive.messagebridge.messenger.forge.event.ForgeBEventConsumer
import ru.astrainteractive.messagebridge.messenger.forge.event.ForgeEvents

class ForgeMessengerModule(
    coreModule: CoreModule,
    bEventChannel: BEventChannel,
) {

    private val minecraftMessageController = ForgeBEventConsumer(
        translationKrate = coreModule.translationKrate,
        dispatchers = coreModule.dispatchers,
        platformServer = coreModule.platformServer,
        bEventReceiver = bEventChannel,
    )

    val lifecycle = Lifecycle.Lambda(onDisable = { minecraftMessageController.cancel() })

    init {
        ForgeEvents(
            configKrate = coreModule.configKrate,
            ioScope = coreModule.ioScope,
            bEventConsumer = bEventChannel
        )
    }
}
