package ru.astrainteractive.messagebridge.messenger.api.discord.api

import net.dv8tion.jda.api.requests.RestAction

interface RestActionAwaiter {
    suspend fun <T> await(action: RestAction<T>): T
}
