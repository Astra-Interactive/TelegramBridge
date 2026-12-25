package ru.astrainteractive.messagebridge.core.api.config.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class PluginConfiguration(
    @SerialName("jdaConfig")
    val jdaConfig: JdaConfig = JdaConfig(),
    @SerialName("tgConfig")
    val tgConfig: TelegramConfig = TelegramConfig(),
    @SerialName("displayJoinMessage")
    val displayJoinMessage: Boolean = true,
    @SerialName("displayLeaveMessage")
    val displayLeaveMessage: Boolean = true,
    @SerialName("displayDeathMessage")
    val displayDeathMessage: Boolean = true,
    @SerialName("link")
    val link: Link? = null
) {
    @Serializable
    data class Link(
        @SerialName("linkDiscordRole")
        val linkDiscordRole: String,
        @SerialName("linkLuckPermsRole")
        val linkLuckPermsRole: String
    )

    @Serializable
    data class Proxy(
        @SerialName("host")
        val host: String,
        @SerialName("port")
        val port: Int,
        @SerialName("username")
        val username: String,
        @SerialName("password")
        val password: String
    )

    @Serializable
    data class JdaConfig(
        @SerialName("token")
        val token: String = "",
        @SerialName("activity")
        val activity: String = "",
        @SerialName("channelId")
        val channelId: ChannelId = ChannelId(""),
        @SerialName("replyPreviewLength")
        val replyPreviewLength: Int = 60,
        @SerialName("relayedMessageCacheSize")
        val relayedMessageCacheSize: Int = 1000,
        @SerialName("proxy")
        val proxy: Proxy? = null
    )

    @Serializable
    data class TelegramConfig(
        @SerialName("token")
        val token: String = "",
        @SerialName("chat_id")
        val chatID: String = "",
        @SerialName("topic_id")
        val topicID: String = "",
        @SerialName("max_telegram_message_length")
        val maxTelegramMessageLength: Int = 90,
        @SerialName("reply_preview_length")
        val replyPreviewLength: Int = 160,
        @SerialName("relayed_message_cache_size")
        val relayedMessageCacheSize: Int = 1000,
        @SerialName("display_name_regex")
        val displayNameRegex: String = ".*",
        @SerialName("proxy")
        val proxy: Proxy? = null
    )
}
