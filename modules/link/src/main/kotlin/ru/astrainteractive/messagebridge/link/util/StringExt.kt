package ru.astrainteractive.messagebridge.link.util

import ru.astrainteractive.messagebridge.link.code.model.CodeUser

internal fun String.toLinkCode(): Int? {
    val linkCommand = "/link"
    if (!startsWith(linkCommand)) return null
    return replace("$linkCommand ", "").toIntOrNull() ?: CodeUser.INVALID_LINK_CODE
}
