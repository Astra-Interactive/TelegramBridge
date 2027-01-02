@file:Suppress("DataClassContainsFunctions", "ExpressionBodyOnOneLine", "FileLength")

package ru.astrainteractive.messagebridge.core.api.config.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import ru.astrainteractive.astralibs.command.api.exception.CommandErrorMessages
import ru.astrainteractive.astralibs.command.api.reload.ReloadMessages
import ru.astrainteractive.astralibs.localization.component.LocalizableComponent
import ru.astrainteractive.astralibs.localization.component.PlaceholderReplacement
import ru.astrainteractive.astralibs.localization.component.replace
import ru.astrainteractive.astralibs.localization.component.replaceAll
import ru.astrainteractive.astralibs.localization.locale.MinecraftLocales
import ru.astrainteractive.astralibs.localization.text.LocalizedText
import ru.astrainteractive.messagebridge.core.api.text.model.TextPreview

@Serializable
data class PluginTranslation(
    @SerialName("command_error")
    val commandError: CommandError = CommandError(),
    @SerialName("reload")
    val reload: Reload = Reload(),
    @SerialName("send")
    val send: Send = Send(),
    @SerialName("chat")
    val chat: Chat = Chat(),
    @SerialName("dao")
    val player: Player = Player(),
    @SerialName("server")
    val server: Server = Server(),
    @SerialName("online_players")
    val onlinePlayers: OnlinePlayers = OnlinePlayers(),
    @SerialName("link")
    val link: Link = Link(),
    @SerialName("unlink")
    val unlink: Unlink = Unlink()
) {
    @Serializable
    data class CommandError(
        @SerialName("no_permission")
        override val noPermission: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "&#db2c18У вас нет прав!")
            translation(MinecraftLocales.EN_US, "&#db2c18You don't have permission!")
        },
        @SerialName("wrong_usage")
        override val wrongUsage: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "&#db2c18Команда введена неверно!")
            translation(MinecraftLocales.EN_US, "&#db2c18Wrong usage!")
        },
        @SerialName("only_player_command")
        override val playersOnly: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "&#db2c18Эта команда только для игроков!")
            translation(MinecraftLocales.EN_US, "&#db2c18This command is for players only!")
        },
        @SerialName("player_not_found")
        override val playerNotFound: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "&#db2c18Игрок не найден!")
            translation(MinecraftLocales.EN_US, "&#db2c18Player not found!")
        },
        @SerialName("invalid_argument")
        override val invalidArgument: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "&#db2c18Неверное значение аргумента!")
            translation(MinecraftLocales.EN_US, "&#db2c18Invalid argument value!")
        },
        @SerialName("unknown_error")
        override val unknownError: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "&#db2c18Команда не сработала: неизвестная ошибка")
            translation(MinecraftLocales.EN_US, "&#db2c18The command failed with an unknown error")
        }
    ) : CommandErrorMessages

    @Serializable
    data class Reload(
        @SerialName("started")
        override val started: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "&#dbbb18Перезагружаю плагин")
            translation(MinecraftLocales.EN_US, "&#dbbb18Reloading the plugin")
        },
        @SerialName("completed")
        override val completed: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "&#42f596Плагин перезагружен")
            translation(MinecraftLocales.EN_US, "&#42f596Reload complete")
        }
    ) : ReloadMessages

    @Serializable
    data class Send(
        @SerialName("accepted")
        val accepted: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "&#42f596Объявление передано на отправку")
            translation(MinecraftLocales.EN_US, "&#42f596Sending the announcement")
        },
        @SerialName("empty_text")
        val emptyText: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "&#db2c18Текст объявления пуст!")
            translation(MinecraftLocales.EN_US, "&#db2c18The announcement text is empty!")
        },
        @SerialName("unknown_target")
        private val unknownTarget: LocalizedText = LocalizedText.build {
            translation(
                MinecraftLocales.RU_RU,
                "&#db2c18Неизвестный получатель %target%. Укажите all, telegram или discord"
            )
            translation(MinecraftLocales.EN_US, "&#db2c18Unknown target %target%. Use all, telegram or discord")
        }
    ) {
        fun unknownTarget(target: String): LocalizableComponent = unknownTarget.replace("%target%", target)
    }

    @Serializable
    data class Chat(
        @SerialName("to_minecraft")
        private val toMinecraft: LocalizedText = LocalizedText.shared("[%from%] &#27A1E0%dao%: &#FFFFFF%message%"),
        @SerialName("to_minecraft_reply")
        private val toMinecraftReply: LocalizedText = LocalizedText.build {
            translation(
                MinecraftLocales.RU_RU,
                "[%from%] &#27A1E0%dao% " +
                    "<hover:show_text:'&#8A8A8AОтвет на сообщение &#27A1E0%reply_player%&#8A8A8A:<newline>" +
                    "&#FFFFFF%reply_message%'>&#8A8A8A↪ %reply_player%</hover>&#27A1E0: &#FFFFFF%message%"
            )
            translation(
                MinecraftLocales.EN_US,
                "[%from%] &#27A1E0%dao% " +
                    "<hover:show_text:'&#8A8A8AReply to &#27A1E0%reply_player%&#8A8A8A:<newline>" +
                    "&#FFFFFF%reply_message%'>&#8A8A8A↪ %reply_player%</hover>&#27A1E0: &#FFFFFF%message%"
            )
        },
        @SerialName("reply_media")
        private val replyMedia: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "[медиа]")
            translation(MinecraftLocales.EN_US, "[media]")
        },
        @SerialName("to_telegram")
        private val toTelegram: LocalizedText = LocalizedText.shared("[%from%] %dao%:\n%message%"),
        @SerialName("to_telegram_reply")
        private val toTelegramReply: LocalizedText = LocalizedText.shared("[%from%] %dao%:\n%quote%\n%message%"),
        @SerialName("reply_quote")
        private val replyQuote: LocalizedText = LocalizedText.shared("%reply_player%: %reply_message%"),
        @SerialName("reply_server")
        val replyServer: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "[сервер]")
            translation(MinecraftLocales.EN_US, "[server]")
        },
        @SerialName("to_discord_username")
        private val toDiscordUsername: LocalizedText = LocalizedText.shared("[%from%] %dao%"),
        @SerialName("to_discord_reply")
        private val toDiscordReply: LocalizedText = LocalizedText.shared("-# ↪ %quote%\n%message%"),
        @SerialName("illegal_display_name")
        val illegalDisplayName: LocalizedText = LocalizedText.build {
            translation(
                MinecraftLocales.RU_RU,
                "Ваше имя содержит недопустимые символы. Установите @username в настройках профиля Telegram."
            )
            translation(
                MinecraftLocales.EN_US,
                "Your name contains characters that are not allowed. Set a @username in your Telegram profile settings."
            )
        },
        @SerialName("anonymous_author")
        val anonymousAuthor: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "Анонимус")
            translation(MinecraftLocales.EN_US, "Anonymous")
        }
    ) {
        fun toMinecraft(
            playerName: String,
            message: String,
            from: String
        ): LocalizableComponent = toMinecraft.replaceAll(
            PlaceholderReplacement.plain("%dao%", playerName),
            PlaceholderReplacement.plain("%message%", message),
            PlaceholderReplacement.plain("%from%", from)
        )

        fun toTelegram(
            playerName: String,
            message: String,
            from: String
        ): LocalizableComponent = toTelegram.replaceAll(
            PlaceholderReplacement.plain("%dao%", playerName),
            PlaceholderReplacement.plain("%message%", message),
            PlaceholderReplacement.plain("%from%", from)
        )

        fun toTelegramReply(
            playerName: String,
            message: String,
            from: String,
            quote: String
        ): LocalizableComponent = toTelegramReply.replaceAll(
            PlaceholderReplacement.plain("%dao%", playerName),
            PlaceholderReplacement.plain("%message%", message),
            PlaceholderReplacement.plain("%from%", from),
            PlaceholderReplacement.plain("%quote%", quote)
        )

        fun replyQuote(
            replyPlayerName: String,
            replyMessage: String
        ): LocalizableComponent {
            val replyMessageReplacement = if (replyMessage.isBlank()) {
                PlaceholderReplacement(placeholder = "%reply_message%", value = replyMedia)
            } else {
                PlaceholderReplacement.plain("%reply_message%", replyMessage)
            }
            return replyQuote.replaceAll(
                PlaceholderReplacement.plain("%reply_player%", replyPlayerName),
                replyMessageReplacement
            )
        }

        fun toDiscordUsername(
            playerName: String,
            from: String
        ): LocalizableComponent = toDiscordUsername.replaceAll(
            PlaceholderReplacement.plain("%dao%", playerName),
            PlaceholderReplacement.plain("%from%", from)
        )

        fun toDiscordReply(
            message: String,
            quote: String
        ): LocalizableComponent = toDiscordReply.replaceAll(
            PlaceholderReplacement.plain("%message%", message),
            PlaceholderReplacement.plain("%quote%", quote)
        )

        fun toMinecraftReply(
            playerName: String,
            message: String,
            from: String,
            replyPlayerName: String,
            replyMessage: String
        ): LocalizableComponent {
            val replyMessageReplacement = if (replyMessage.isBlank()) {
                PlaceholderReplacement(placeholder = "%reply_message%", value = replyMedia)
            } else {
                PlaceholderReplacement.plain(
                    "%reply_message%",
                    TextPreview.of(replyMessage, MAX_REPLY_PREVIEW_LENGTH).value
                )
            }
            return toMinecraftReply.replaceAll(
                PlaceholderReplacement.plain("%dao%", playerName),
                PlaceholderReplacement.plain("%message%", message),
                PlaceholderReplacement.plain("%from%", from),
                PlaceholderReplacement.plain("%reply_player%", replyPlayerName),
                replyMessageReplacement
            )
        }

        companion object {
            private const val MAX_REPLY_PREVIEW_LENGTH = 200
        }
    }

    @Serializable
    data class Player(
        @SerialName("joined")
        private val joined: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "Игрок %dao% присоединился")
            translation(MinecraftLocales.EN_US, "Player %dao% joined")
        },
        @SerialName("joined_first_time")
        private val joinedFirstTime: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "🥳 Игрок %dao% присоединился впервые!")
            translation(MinecraftLocales.EN_US, "🥳 Player %dao% joined for the first time!")
        },
        @SerialName("left")
        private val left: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "Игрок %dao% покинул нас")
            translation(MinecraftLocales.EN_US, "Player %dao% left")
        },
        @SerialName("died")
        private val died: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "Игрок %dao% сдох от %cause%")
            translation(MinecraftLocales.EN_US, "Player %dao% died: %cause%")
        },
        @SerialName("unknown_death_cause")
        private val unknownDeathCause: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "Просто так")
            translation(MinecraftLocales.EN_US, "unknown cause")
        },
        @SerialName("discord_joined")
        private val discordJoined: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "%dao% присоединился")
            translation(MinecraftLocales.EN_US, "%dao% joined")
        },
        @SerialName("discord_joined_first_time")
        private val discordJoinedFirstTime: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "%dao% присоединился впервые!")
            translation(MinecraftLocales.EN_US, "%dao% joined for the first time!")
        },
        @SerialName("discord_left")
        private val discordLeft: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "%dao% покинул нас")
            translation(MinecraftLocales.EN_US, "%dao% left")
        },
        @SerialName("discord_died_of_unknown_cause")
        private val discordDiedOfUnknownCause: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "%dao% сдох =))")
            translation(MinecraftLocales.EN_US, "%dao% died =))")
        }
    ) {
        fun joined(name: String): LocalizableComponent = joined.replace("%dao%", name)

        fun joinedFirstTime(name: String): LocalizableComponent = joinedFirstTime.replace("%dao%", name)

        fun left(name: String): LocalizableComponent = left.replace("%dao%", name)

        fun discordJoined(name: String): LocalizableComponent = discordJoined.replace("%dao%", name)

        fun discordJoinedFirstTime(name: String): LocalizableComponent = discordJoinedFirstTime.replace("%dao%", name)

        fun discordLeft(name: String): LocalizableComponent = discordLeft.replace("%dao%", name)

        fun discordDiedOfUnknownCause(name: String): LocalizableComponent {
            return discordDiedOfUnknownCause.replace("%dao%", name)
        }

        fun died(name: String, cause: String?): LocalizableComponent {
            val causeReplacement = if (cause == null) {
                PlaceholderReplacement(placeholder = "%cause%", value = unknownDeathCause)
            } else {
                PlaceholderReplacement.plain("%cause%", cause)
            }
            return died.replaceAll(PlaceholderReplacement.plain("%dao%", name), causeReplacement)
        }
    }

    @Serializable
    data class Server(
        @SerialName("started")
        val started: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "✅ Сервер запущен")
            translation(MinecraftLocales.EN_US, "✅ The server has started")
        },
        @SerialName("stopped")
        val stopped: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "🛑 Сервер остановлен")
            translation(MinecraftLocales.EN_US, "🛑 The server has stopped")
        },
        @SerialName("discord_started")
        val discordStarted: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "✅ **Сервер запущен**")
            translation(MinecraftLocales.EN_US, "✅ **The server has started**")
        },
        @SerialName("discord_stopped")
        val discordStopped: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "🛑 **Сервер остановлен**")
            translation(MinecraftLocales.EN_US, "🛑 **The server has stopped**")
        },
        @SerialName("discord_topic_starting")
        val discordTopicStarting: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "Сервер только что запустился...")
            translation(MinecraftLocales.EN_US, "The server has just started...")
        }
    )

    @Serializable
    data class OnlinePlayers(
        @SerialName("message")
        private val message: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "Игроков онлайн: %count%\n%players%")
            translation(MinecraftLocales.EN_US, "Players online: %count%\n%players%")
        },
        @SerialName("discord_topic")
        private val discordTopic: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "Игроков в сети: %count%")
            translation(MinecraftLocales.EN_US, "Players online: %count%")
        }
    ) {
        fun message(count: Int, players: String): LocalizableComponent = message.replaceAll(
            PlaceholderReplacement.plain("%count%", "$count"),
            PlaceholderReplacement.plain("%players%", players)
        )

        fun discordTopic(count: Int): LocalizableComponent = discordTopic.replace("%count%", "$count")
    }

    @Serializable
    data class Link(
        @SerialName("code_created")
        private val codeCreated: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "&#42f596Ваш код: %code%. Используйте /link <code> в TG или Discord.")
            translation(MinecraftLocales.EN_US, "&#42f596Your code: %code%. Use /link <code> in Telegram or Discord.")
        },
        @SerialName("already_linked")
        val alreadyLinked: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "Вы уже привязали аккаунт этим способом")
            translation(MinecraftLocales.EN_US, "You have already linked an account this way")
        },
        @SerialName("account_linked_to_another_player")
        val accountTaken: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "Этот аккаунт уже привязан к другому игроку")
            translation(MinecraftLocales.EN_US, "This account is already linked to another player")
        },
        @SerialName("no_code_found")
        val noCodeFound: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "Код не найден. Используйте /link в игре для создания кода")
            translation(MinecraftLocales.EN_US, "Code not found. Use /link in the game to create one")
        },
        @SerialName("no_username")
        val noUsername: LocalizedText = LocalizedText.build {
            translation(
                MinecraftLocales.RU_RU,
                "У вас не задан username в Telegram. Установите @username в настройках профиля и попробуйте снова."
            )
            translation(
                MinecraftLocales.EN_US,
                "You have no Telegram username. Set a @username in your profile settings and try again."
            )
        },
        @SerialName("not_server_member")
        val notServerMember: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "Привязка невозможна, если вы не состоите на Discord-сервере")
            translation(MinecraftLocales.EN_US, "You can't link your account until you join the Discord server")
        },
        @SerialName("unknown_error")
        val unknownError: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "Неизвестная ошибка")
            translation(MinecraftLocales.EN_US, "Unknown error")
        },
        @SerialName("success")
        val success: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "Аккаунт привязан")
            translation(MinecraftLocales.EN_US, "Your account is linked")
        },
        @SerialName("user_info")
        private val userInfo: LocalizedText = LocalizedText.shared(
            "DiscordID: %discord_id%; telegramUsername: %telegram_username%; minecraftUUID: %minecraft_uuid%"
        )
    ) {
        fun codeCreated(code: Int): LocalizableComponent = codeCreated.replace("%code%", "$code")

        fun userInfo(
            discordId: String,
            telegramUsername: String,
            minecraftUuid: String
        ): LocalizableComponent = userInfo.replaceAll(
            PlaceholderReplacement.plain("%discord_id%", discordId),
            PlaceholderReplacement.plain("%telegram_username%", telegramUsername),
            PlaceholderReplacement.plain("%minecraft_uuid%", minecraftUuid)
        )
    }

    @Serializable
    data class Unlink(
        @SerialName("success")
        val success: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "&#42f596Аккаунт отвязан")
            translation(MinecraftLocales.EN_US, "&#42f596Your account is unlinked")
        },
        @SerialName("not_linked")
        val notLinked: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "Ваш аккаунт не привязан")
            translation(MinecraftLocales.EN_US, "Your account is not linked")
        },
        @SerialName("player_not_linked")
        val playerNotLinked: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "Аккаунт игрока не привязан")
            translation(MinecraftLocales.EN_US, "The player's account is not linked")
        },
        @SerialName("player_success")
        val playerSuccess: LocalizedText = LocalizedText.build {
            translation(MinecraftLocales.RU_RU, "&#42f596Аккаунт игрока отвязан")
            translation(MinecraftLocales.EN_US, "&#42f596The player's account is unlinked")
        }
    )
}
