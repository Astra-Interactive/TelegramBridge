package ru.astrainteractive.messagebridge.core.api.command.fake

import com.mojang.brigadier.context.CommandContext
import kotlinx.coroutines.CoroutineExceptionHandler
import ru.astrainteractive.astralibs.command.api.exception.CommandExceptionHandler

class FakeCommandExceptionHandler : CommandExceptionHandler {
    val failures: MutableList<Throwable> = mutableListOf()

    override fun onFailure(ctx: CommandContext<Any>, t: Throwable) {
        failures += t
    }

    override fun coroutineExceptionHandler(ctx: CommandContext<Any>): CoroutineExceptionHandler {
        return CoroutineExceptionHandler { _, t -> failures += t }
    }
}
