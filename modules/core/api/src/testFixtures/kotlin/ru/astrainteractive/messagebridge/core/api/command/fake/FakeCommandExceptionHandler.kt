package ru.astrainteractive.messagebridge.core.api.command.fake

import com.mojang.brigadier.context.CommandContext
import kotlinx.coroutines.CoroutineExceptionHandler
import ru.astrainteractive.messagebridge.core.api.command.api.CommandExceptionHandler
import java.util.Collections

class FakeCommandExceptionHandler : CommandExceptionHandler {
    val failures: MutableList<Throwable> = Collections.synchronizedList(mutableListOf())

    override fun handle(ctx: CommandContext<Any>, t: Throwable) {
        failures += t
    }

    override fun coroutineExceptionHandler(ctx: CommandContext<Any>): CoroutineExceptionHandler {
        return CoroutineExceptionHandler { _, t -> failures += t }
    }
}
