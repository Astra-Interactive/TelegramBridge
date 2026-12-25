package ru.astrainteractive.messagebridge.messenger.api.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@JvmInline
value class DiscordMessageId(
    @SerialName("value")
    val value: Long
)
