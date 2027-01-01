package ru.astrainteractive.messagebridge.messenger.discord.connection

import club.minnced.discord.webhook.WebhookClient
import club.minnced.discord.webhook.WebhookClientBuilder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import net.dv8tion.jda.api.JDA
import ru.astrainteractive.klibs.mikro.core.logging.JUtiltLogger
import ru.astrainteractive.klibs.mikro.core.logging.Logger
import ru.astrainteractive.messagebridge.messenger.api.discord.api.RestActionAwaiter
import java.util.concurrent.ThreadFactory

internal class DiscordWebhookConnector(
    private val restActionAwaiter: RestActionAwaiter
) : Logger by JUtiltLogger("MessageBridge-DiscordWebhookConnector") {
    @Suppress("ThreadPrimitive")
    private fun daemonThreadFactory(): ThreadFactory {
        return ThreadFactory { job: Runnable? ->
            val thread = Thread(job)
            thread.name = "Thread name"
            thread.isDaemon = true
            thread
        }
    }

    fun connect(jda: JDA, channelId: String): Flow<WebhookClient> {
        return flow {
            jda.awaitReady()
            val channel = jda.getTextChannelById(channelId) ?: error("Could not find channel $channelId")
            val webhook = restActionAwaiter.await(channel.retrieveWebhooks())
                .filter { existingWebhook -> existingWebhook.token != null }
                .firstOrNull { existingWebhook -> existingWebhook.name == "BRIDGE_HOOK_$channelId" }
                ?: restActionAwaiter.await(channel.createWebhook("BRIDGE_HOOK_$channelId"))
            verbose { "#connect channel: $channelId, webhook: ${webhook.id}" }
            val client = WebhookClientBuilder(webhook.url)
                .setHttpClient(jda.httpClient)
                .setThreadFactory(daemonThreadFactory())
                .setWait(true)
                .build()
            verbose { "#connect WebhookClientBuilder: created" }
            emit(client)
        }
    }
}
