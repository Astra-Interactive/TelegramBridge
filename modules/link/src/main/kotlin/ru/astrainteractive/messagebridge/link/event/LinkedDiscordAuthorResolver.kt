package ru.astrainteractive.messagebridge.link.event

import ru.astrainteractive.klibs.mikro.core.logging.JUtiltLogger
import ru.astrainteractive.klibs.mikro.core.logging.Logger
import ru.astrainteractive.messagebridge.link.api.LinkedPlayerRepository
import ru.astrainteractive.messagebridge.messenger.api.discord.api.DiscordAuthorResolver
import ru.astrainteractive.messagebridge.messenger.api.model.Text
import java.util.UUID

internal class LinkedDiscordAuthorResolver(
    private val linkedPlayerRepository: LinkedPlayerRepository
) : DiscordAuthorResolver, Logger by JUtiltLogger("MessageBridge-LinkedDiscordAuthorResolver") {
    override suspend fun discordUserId(text: Text): Long? {
        val linkedPlayer = when (text) {
            is Text.Discord -> linkedPlayerRepository.loadByDiscordId(text.authorId.value)
            is Text.Minecraft -> linkedPlayerRepository.loadByUuid(UUID.fromString(text.uuid))
            is Text.Telegram -> linkedPlayerRepository.loadByTelegramId(text.authorId.value)
        }
        return linkedPlayer
            .onFailure { t -> error(t) { "#discordUserId could not read the link of ${text.author}" } }
            .getOrNull()
            ?.discord
            ?.id
    }
}
