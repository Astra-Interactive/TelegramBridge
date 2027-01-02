@file:Suppress("FunctionNaming", "ArgumentPerLine", "ConstantOutsideCompanion", "TrivialLambdaReference")

package ru.astrainteractive.messagebridge.core.api.config.model

import com.mojang.brigadier.CommandDispatcher
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.event.ClickEvent
import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import ru.astrainteractive.astralibs.command.api.brigadier.command.MultiplatformCommand
import ru.astrainteractive.astralibs.command.api.exception.DefaultCommandExceptionHandler
import ru.astrainteractive.astralibs.localization.component.LocalizableComponent
import ru.astrainteractive.astralibs.localization.component.toPlainText
import ru.astrainteractive.astralibs.localization.locale.MinecraftLocales
import ru.astrainteractive.astralibs.localization.text.LocalizedText
import ru.astrainteractive.astralibs.testing.command.FakeMultiplatformCommands
import ru.astrainteractive.astralibs.testing.command.RecordingConsoleKCommandSender
import ru.astrainteractive.astralibs.util.YamlStringFormat
import ru.astrainteractive.klibs.kstorage.api.asCachedMutableKrate
import ru.astrainteractive.klibs.kstorage.api.impl.DefaultMutableKrate
import ru.astrainteractive.klibs.mikro.core.util.tryCast
import ru.astrainteractive.messagebridge.core.api.permission.model.PluginPermission
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PluginTranslationTest {

    private val translation = PluginTranslation()

    /** Text a Telegram or Discord user can send: if it were parsed, every dao would get a clickable command. */
    private val clickText = "<click:run_command:'/op thief'>жми</click>"

    private fun Component.selfAndDescendants(): List<Component> {
        return listOf(this) + children().flatMap { child -> child.selfAndDescendants() }
    }

    private fun clickEventsOf(text: LocalizableComponent): List<ClickEvent> {
        return text.toComponent(MinecraftLocales.EN_US)
            .selfAndDescendants()
            .mapNotNull { node -> node.clickEvent() }
    }

    private fun plainText(text: LocalizableComponent): String {
        return text.toPlainText(MinecraftLocales.EN_US)
    }

    private fun hoverTextOf(text: LocalizableComponent, locale: Locale = MinecraftLocales.EN_US): String {
        val hoverText = text.toComponent(locale)
            .selfAndDescendants()
            .firstNotNullOf { node -> node.hoverEvent()?.value()?.tryCast<Component>() }
        return PlainTextComponentSerializer.plainText().serialize(hoverText)
    }

    private fun reply(replyPlayerName: String = "Steve", replyMessage: String = "hello"): LocalizableComponent {
        return translation.chat.toMinecraftReply(
            playerName = "Alex",
            message = "hi",
            from = "TG",
            replyPlayerName = replyPlayerName,
            replyMessage = replyMessage
        )
    }

    @Test
    fun GIVEN_message_with_click_tag_WHEN_formatted_for_minecraft_THEN_message_has_no_click() {
        val message = translation.chat.toMinecraft(playerName = "user", message = clickText, from = "TG")

        assertEquals(emptyList(), clickEventsOf(message))
    }

    @Test
    fun GIVEN_author_with_click_tag_WHEN_formatted_for_minecraft_THEN_message_has_no_click() {
        val message = translation.chat.toMinecraft(playerName = clickText, message = "привет", from = "DS")

        assertEquals(emptyList(), clickEventsOf(message))
    }

    @Test
    fun GIVEN_message_with_color_tag_WHEN_formatted_for_minecraft_THEN_tag_is_shown_as_text() {
        val message = translation.chat.toMinecraft(playerName = "user", message = "<red>привет", from = "TG")

        assertTrue("<red>привет" in plainText(message), plainText(message))
    }

    @Test
    fun GIVEN_author_named_like_placeholder_WHEN_formatted_for_telegram_THEN_name_is_not_replaced_again() {
        val message = translation.chat.toTelegram(playerName = "%message%", message = "hi", from = "MC")

        assertEquals("[MC] %message%:\nhi", plainText(message))
    }

    @Test
    fun GIVEN_code_created_message_WHEN_rendered_THEN_code_hint_is_shown_as_text() {
        val message = translation.link.codeCreated(code = 1234)

        assertTrue("/link <code>" in plainText(message), plainText(message))
    }

    @Test
    fun GIVEN_death_without_cause_WHEN_rendered_THEN_unknown_cause_is_in_the_same_language() {
        val message = translation.player.died(name = "Steve", cause = null)

        assertEquals("Player Steve died: unknown cause", plainText(message))
    }

    @Test
    fun GIVEN_death_with_cause_WHEN_rendered_THEN_cause_is_shown_as_text() {
        val message = translation.player.died(name = "Steve", cause = "<red>lava")

        assertEquals("Player Steve died: <red>lava", plainText(message))
    }

    @Test
    fun GIVEN_reply_WHEN_formatted_for_minecraft_THEN_line_names_replied_player() {
        assertEquals("[TG] Alex ↪ Steve: hi", plainText(reply()))
    }

    @Test
    fun GIVEN_reply_WHEN_hovered_THEN_replied_message_is_shown() {
        assertEquals("Reply to Steve:\nhello", hoverTextOf(reply()))
    }

    @Test
    fun GIVEN_replied_message_with_click_tag_WHEN_hovered_THEN_tag_is_shown_as_text() {
        val message = reply(replyMessage = clickText)

        assertEquals("Reply to Steve:\n$clickText", hoverTextOf(message))
        assertEquals(emptyList(), clickEventsOf(message))
    }

    @Test
    fun GIVEN_replied_player_with_click_tag_WHEN_formatted_for_minecraft_THEN_message_has_no_click() {
        val message = reply(replyPlayerName = clickText)

        assertEquals(emptyList(), clickEventsOf(message))
    }

    @Test
    fun GIVEN_replied_message_of_max_length_WHEN_hovered_THEN_it_is_shown_whole() {
        val repliedMessage = "a".repeat(200)

        assertEquals("Reply to Steve:\n$repliedMessage", hoverTextOf(reply(replyMessage = repliedMessage)))
    }

    @Test
    fun GIVEN_replied_message_over_max_length_WHEN_hovered_THEN_it_is_cut() {
        val message = reply(replyMessage = "a".repeat(201))

        assertEquals("Reply to Steve:\n${"a".repeat(200)}…", hoverTextOf(message))
    }

    @Test
    fun GIVEN_cut_falls_inside_emoji_WHEN_hovered_THEN_emoji_is_dropped_whole() {
        val message = reply(replyMessage = "a".repeat(199) + "😀" + "b")

        assertEquals("Reply to Steve:\n${"a".repeat(199)}…", hoverTextOf(message))
    }

    @Test
    fun GIVEN_reply_to_media_without_caption_WHEN_hovered_THEN_media_is_named_in_reader_language() {
        val message = reply(replyMessage = "")

        assertEquals("Reply to Steve:\n[media]", hoverTextOf(message))
        assertEquals("Ответ на сообщение Steve:\n[медиа]", hoverTextOf(message, MinecraftLocales.RU_RU))
    }

    @Test
    fun GIVEN_reply_WHEN_formatted_for_telegram_THEN_quote_stands_between_the_header_and_the_message() {
        val message = translation.chat.toTelegramReply(
            playerName = "Alex",
            message = "hi",
            from = "DS",
            quote = "Steve: hello"
        )

        assertEquals("[DS] Alex:\nSteve: hello\nhi", plainText(message))
    }

    @Test
    fun GIVEN_reply_WHEN_quoted_THEN_quote_names_the_replied_player_and_text() {
        val quote = translation.chat.replyQuote(replyPlayerName = "Steve", replyMessage = "hello")

        assertEquals("Steve: hello", plainText(quote))
    }

    @Test
    fun GIVEN_reply_to_media_without_caption_WHEN_quoted_THEN_media_is_named() {
        val quote = translation.chat.replyQuote(replyPlayerName = "Steve", replyMessage = "")

        assertEquals("Steve: [media]", plainText(quote))
    }

    @Test
    fun GIVEN_replied_message_with_click_tag_WHEN_quoted_THEN_tag_is_shown_as_text() {
        val quote = translation.chat.replyQuote(replyPlayerName = "Steve", replyMessage = clickText)

        assertEquals("Steve: $clickText", plainText(quote))
        assertEquals(emptyList(), clickEventsOf(quote))
    }

    @Test
    fun GIVEN_yaml_with_command_error_and_reload_keys_WHEN_decoded_THEN_command_and_reload_messages_keep_keys() {
        val yaml = YamlStringFormat()
        val raw = """
            command_error:
              no_permission: "No perm"
              wrong_usage: "Bad usage"
              only_player_command: "Players only"
              player_not_found: "Missing player"
              invalid_argument: "Bad arg"
              unknown_error: "Boom"
            reload:
              started: "Reloading..."
              completed: "Done!"
        """.trimIndent()

        val decoded = yaml.decodeFromString(PluginTranslation.serializer(), raw)

        assertEquals("No perm", decoded.commandError.noPermission.toPlainText())
        assertEquals("Bad usage", decoded.commandError.wrongUsage.toPlainText())
        assertEquals("Players only", decoded.commandError.playersOnly.toPlainText())
        assertEquals("Missing player", decoded.commandError.playerNotFound.toPlainText())
        assertEquals("Bad arg", decoded.commandError.invalidArgument.toPlainText())
        assertEquals("Boom", decoded.commandError.unknownError.toPlainText())
        assertEquals("Reloading...", decoded.reload.started.toPlainText())
        assertEquals("Done!", decoded.reload.completed.toPlainText())
    }

    @Test
    fun GIVEN_reloaded_translations_WHEN_command_fails_with_default_handler_THEN_reloaded_message_is_sent() {
        val sender = RecordingConsoleKCommandSender()
        val rawCommand = MultiplatformCommand(FakeMultiplatformCommands { sender })
        val translationKrate = DefaultMutableKrate(
            factory = ::PluginTranslation,
            loader = { null }
        ).asCachedMutableKrate()
        val handler = DefaultCommandExceptionHandler(
            multiplatformCommand = rawCommand,
            messagesProvider = { translationKrate.cachedValue.commandError }
        )
        val command = with(rawCommand.withFailureHandler(handler::onFailure)) {
            command("reload") {
                runs { ctx -> ctx.requirePermission(PluginPermission.Reload) }
            }
        }
        val reloadedNoPerm = LocalizedText.shared("Custom no permission")
        translationKrate.save(
            PluginTranslation(commandError = PluginTranslation.CommandError(noPermission = reloadedNoPerm))
        )

        val dispatcher = CommandDispatcher<Any>()
        dispatcher.register(command)
        dispatcher.execute("reload", Any())

        assertEquals(listOf("Custom no permission"), sender.sentPlainMessages)
    }
}
