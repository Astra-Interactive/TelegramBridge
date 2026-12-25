package ru.astrainteractive.messagebridge.link.api

import java.util.UUID

fun interface LinkedRoleRemover {
    operator fun invoke(uuid: UUID)
}
