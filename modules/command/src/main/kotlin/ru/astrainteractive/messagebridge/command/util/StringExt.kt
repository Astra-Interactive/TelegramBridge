package ru.astrainteractive.messagebridge.command.util

private val LEGACY_COLOR_REGEX = Regex(
    pattern = "§#[0-9a-f]{6}|§x(§[0-9a-f]){6}|§[0-9a-fk-or]",
    option = RegexOption.IGNORE_CASE
)

internal fun String.stripLegacyColors(): String = replace(LEGACY_COLOR_REGEX, "")
