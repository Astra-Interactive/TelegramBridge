package ru.astrainteractive.messagebridge.core.api.config.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
@JvmInline
value class ChannelId(
    @SerialName("value")
    val value: String
)
