package ru.astrainteractive.messagebridge.messenger.discord.connection

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.suspendCancellableCoroutine
import net.dv8tion.jda.api.requests.RestAction
import ru.astrainteractive.messagebridge.messenger.api.discord.api.RestActionAwaiter
import ru.astrainteractive.messagebridge.messenger.api.discord.model.DiscordRequestCancelledError
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

internal class JdaRestActionAwaiter : RestActionAwaiter {
    override suspend fun <T> await(action: RestAction<T>): T {
        return supervisorScope {
            suspendCancellableCoroutine<T> { continuation ->
                action.queue(continuation::resume) { t ->
                    val failure = if (t is CancellationException) DiscordRequestCancelledError(t) else t
                    continuation.resumeWithException(failure)
                }
            }
        }
    }
}
