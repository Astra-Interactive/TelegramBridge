package ru.astrainteractive.messagebridge.messenger.api.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed interface MessageRef {
    @Serializable
    @SerialName("TelegramMessageRef")
    data class Telegram(
        @SerialName("chatId")
        val chatId: ChatId,
        @SerialName("messageId")
        val messageId: TelegramMessageId
    ) : MessageRef

    @Serializable
    @SerialName("DiscordMessageRef")
    data class Discord(
        @SerialName("messageId")
        val messageId: DiscordMessageId
    ) : MessageRef

    @Serializable
    @SerialName("MinecraftMessageRef")
    data class Minecraft(
        @SerialName("messageId")
        val messageId: MinecraftMessageId
    ) : MessageRef
}
