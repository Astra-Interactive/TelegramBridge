package ru.astrainteractive.messagebridge.messenger.api.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
enum class MessageFrom(
    @SerialName("short")
    val short: String
) {
    MINECRAFT("MC"), TELEGRAM("TG"), DISCORD("DS")
}
