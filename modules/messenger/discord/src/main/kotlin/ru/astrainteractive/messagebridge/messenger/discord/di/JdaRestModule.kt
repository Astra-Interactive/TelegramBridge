package ru.astrainteractive.messagebridge.messenger.discord.di

import ru.astrainteractive.messagebridge.messenger.api.discord.api.RestActionAwaiter
import ru.astrainteractive.messagebridge.messenger.discord.connection.JdaRestActionAwaiter

class JdaRestModule {
    val restActionAwaiter: RestActionAwaiter = JdaRestActionAwaiter()
}
