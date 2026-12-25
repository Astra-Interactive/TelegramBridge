package ru.astrainteractive.messagebridge.link.api

import java.util.UUID

fun interface LinkRoleAdder {
    operator fun invoke(uuid: UUID)
}
