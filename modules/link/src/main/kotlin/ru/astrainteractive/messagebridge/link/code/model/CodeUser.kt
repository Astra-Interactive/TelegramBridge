package ru.astrainteractive.messagebridge.link.code.model

import java.util.UUID

internal data class CodeUser(
    val name: String,
    val uuid: UUID
) {
    companion object {
        const val INVALID_LINK_CODE = -1
    }
}
