package ru.astrainteractive.messagebridge.messenger.api.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@SerialName("MessageEvent")
sealed interface BEvent {

    @Serializable
    val from: MessageFrom
}

@Serializable
@SerialName("PlayerDeathMessageEvent")
data class PlayerDeathBEvent(
    @SerialName("name")
    val name: String,
    @SerialName("uuid")
    val uuid: String,
    @SerialName("cause")
    val cause: String? = null
) : BEvent {
    @SerialName("from")
    override val from: MessageFrom = MessageFrom.MINECRAFT
}

@Serializable
@SerialName("PlayerJoinedMessageEvent")
data class PlayerJoinedBEvent(
    @SerialName("name")
    val name: String,
    @SerialName("uuid")
    val uuid: String,
    @SerialName("hasPlayedBefore")
    val hasPlayedBefore: Boolean
) : BEvent {
    @SerialName("from")
    override val from: MessageFrom = MessageFrom.MINECRAFT
}

@Serializable
@SerialName("PlayerLeaveMessageEvent")
data class PlayerLeaveBEvent(
    @SerialName("name")
    val name: String,
    @SerialName("uuid")
    val uuid: String
) : BEvent {
    @SerialName("from")
    override val from: MessageFrom = MessageFrom.MINECRAFT
}

@Serializable
data object ServerClosedBEvent : BEvent {
    @SerialName("from")
    override val from: MessageFrom = MessageFrom.MINECRAFT
}

@Serializable
data object ServerOpenBEvent : BEvent {
    @SerialName("from")
    override val from: MessageFrom = MessageFrom.MINECRAFT
}

@Serializable
@SerialName("AnnouncementMessageEvent")
data class AnnouncementBEvent(
    @SerialName("text")
    val text: String,
    @SerialName("recipients")
    val recipients: Set<MessageFrom>
) : BEvent {
    @SerialName("from")
    override val from: MessageFrom = MessageFrom.MINECRAFT
}

@Serializable
@SerialName("TextMessageEvent")
sealed interface Text : BEvent {
    val author: String
    val text: String

    val reply: Reply?

    val ref: MessageRef

    @Serializable
    data class Reply(
        @SerialName("author")
        val author: String,
        @SerialName("authorId")
        val authorId: AuthorId?,
        @SerialName("text")
        val text: String,
        @SerialName("target")
        val target: MessageRef?
    )

    @Serializable
    @SerialName("TelegramTextMessageEvent")
    data class Telegram(
        @SerialName("author")
        override val author: String,
        @SerialName("text")
        override val text: String,
        @SerialName("authorId")
        val authorId: AuthorId,
        @SerialName("reply")
        override val reply: Reply?,
        @SerialName("ref")
        override val ref: MessageRef.Telegram
    ) : Text {
        @SerialName("from")
        override val from: MessageFrom = MessageFrom.TELEGRAM
    }

    @Serializable
    @SerialName("DiscordTextMessageEvent")
    data class Discord(
        @SerialName("author")
        override val author: String,
        @SerialName("text")
        override val text: String,
        @SerialName("authorId")
        val authorId: AuthorId,
        @SerialName("reply")
        override val reply: Reply?,
        @SerialName("ref")
        override val ref: MessageRef.Discord
    ) : Text {
        @SerialName("from")
        override val from: MessageFrom = MessageFrom.DISCORD
    }

    @Serializable
    @SerialName("MinecraftTextMessageEvent")
    data class Minecraft(
        @SerialName("author")
        override val author: String,
        @SerialName("uuid")
        val uuid: String,
        @SerialName("text")
        override val text: String,
        @SerialName("ref")
        override val ref: MessageRef.Minecraft
    ) : Text {
        @SerialName("from")
        override val from: MessageFrom = MessageFrom.MINECRAFT

        @SerialName("reply")
        override val reply: Reply? = null
    }
}
