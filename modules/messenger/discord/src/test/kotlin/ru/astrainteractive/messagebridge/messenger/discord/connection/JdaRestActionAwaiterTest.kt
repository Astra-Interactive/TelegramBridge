@file:Suppress("FunctionNaming", "ExpressionBodyOnOneLine")

package ru.astrainteractive.messagebridge.messenger.discord.connection

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.test.TestResult
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import net.dv8tion.jda.api.requests.RestAction
import ru.astrainteractive.klibs.mikro.core.util.tryCast
import ru.astrainteractive.messagebridge.messenger.discord.fake.JdaAnswer
import ru.astrainteractive.messagebridge.messenger.discord.fake.jdaFake
import ru.astrainteractive.messagebridge.messenger.discord.model.DiscordRequestCancelledError
import java.util.function.Consumer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.seconds

class JdaRestActionAwaiterTest {
    private val awaiter = JdaRestActionAwaiter()

    private fun failingAction(t: Throwable): RestAction<Unit> = jdaFake(
        mapOf(
            "queue" to JdaAnswer { args ->
                args[1]
                    ?.tryCast<Consumer<Throwable>>()
                    ?.accept(t)
            }
        )
    )

    @Test
    fun GIVEN_request_that_jda_cancels_WHEN_awaited_THEN_it_fails_as_a_cancelled_request(): TestResult {
        return runTest {
            val action = failingAction(CancellationException("RestAction has been cancelled"))

            assertFailsWith<DiscordRequestCancelledError> { awaiter.await(action) }
        }
    }

    @Test
    fun GIVEN_request_that_never_answers_WHEN_caller_times_out_THEN_it_gets_a_timeout_not_cancelled(): TestResult {
        return runTest {
            val action: RestAction<Unit> = jdaFake(mapOf("queue" to null))

            assertFailsWith<TimeoutCancellationException> { withTimeout(1.seconds) { awaiter.await(action) } }
        }
    }

    @Test
    fun GIVEN_request_that_discord_rejects_WHEN_awaited_THEN_the_caller_gets_that_rejection(): TestResult {
        return runTest {
            val action = failingAction(IllegalStateException("10007: Unknown Member"))

            val t = assertFailsWith<IllegalStateException> { awaiter.await(action) }

            assertEquals("10007: Unknown Member", t.message)
        }
    }
}
