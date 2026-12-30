package ru.astrainteractive.messagebridge.command.command

import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.builder.LiteralArgumentBuilder
import com.mojang.brigadier.context.CommandContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import ru.astrainteractive.astralibs.command.api.brigadier.command.MultiplatformCommand
import ru.astrainteractive.astralibs.command.api.exception.LocalizableComponentCommandException
import ru.astrainteractive.klibs.kstorage.api.CachedKrate
import ru.astrainteractive.klibs.kstorage.api.getValue
import ru.astrainteractive.messagebridge.command.util.stripLegacyColors
import ru.astrainteractive.messagebridge.core.api.command.api.CommandExceptionHandler
import ru.astrainteractive.messagebridge.core.api.config.model.PluginTranslation
import ru.astrainteractive.messagebridge.core.api.permission.model.PluginPermission
import ru.astrainteractive.messagebridge.messenger.api.api.BEventConsumer
import ru.astrainteractive.messagebridge.messenger.api.model.AnnouncementBEvent
import ru.astrainteractive.messagebridge.messenger.api.model.MessageFrom

internal class SendLiteralArgumentBuilder(
    private val bEventConsumer: BEventConsumer,
    private val scope: CoroutineScope,
    private val multiplatformCommand: MultiplatformCommand,
    private val commandExceptionHandler: CommandExceptionHandler,
    translationKrate: CachedKrate<PluginTranslation>
) {
    private val translation by translationKrate

    private fun sendAnnouncement(
        ctx: CommandContext<Any>,
        rawText: String,
        recipients: Set<MessageFrom>
    ) {
        with(multiplatformCommand) {
            ctx.requirePermission(PluginPermission.Send)
            val text = rawText.stripLegacyColors().trim()
            if (text.isEmpty()) throw LocalizableComponentCommandException(translation.send.emptyText)
            scope.launch(commandExceptionHandler.coroutineExceptionHandler(ctx)) {
                bEventConsumer.consume(AnnouncementBEvent(text = text, recipients = recipients))
            }
            ctx.getSender().sendMessage(translation.send.accepted)
        }
    }

    private fun LiteralArgumentBuilder<Any>.addTarget(name: String, recipients: Set<MessageFrom>) {
        with(multiplatformCommand) {
            literal(name) {
                argument(
                    "text",
                    StringArgumentType.greedyString()
                ) { textArg ->
                    runs(commandExceptionHandler::handle) { ctx ->
                        sendAnnouncement(
                            ctx = ctx,
                            rawText = ctx.requireArgument(textArg),
                            recipients = recipients
                        )
                    }
                }
                runs(commandExceptionHandler::handle) { ctx ->
                    sendAnnouncement(
                        ctx = ctx,
                        rawText = "",
                        recipients = recipients
                    )
                }
            }
        }
    }

    fun build(): LiteralArgumentBuilder<Any> {
        return with(multiplatformCommand) {
            command("mbsend") {
                addTarget("all", setOf(MessageFrom.TELEGRAM, MessageFrom.DISCORD))
                addTarget("telegram", setOf(MessageFrom.TELEGRAM))
                addTarget("discord", setOf(MessageFrom.DISCORD))
                argument(
                    "target",
                    StringArgumentType.greedyString()
                ) { targetArg ->
                    runs(commandExceptionHandler::handle) { ctx ->
                        ctx.requirePermission(PluginPermission.Send)
                        val target = ctx.requireArgument(targetArg).substringBefore(' ')
                        throw LocalizableComponentCommandException(translation.send.unknownTarget(target))
                    }
                }
                runs(commandExceptionHandler::handle) { ctx ->
                    ctx.requirePermission(PluginPermission.Send)
                    throw LocalizableComponentCommandException(translation.commandError.wrongUsage)
                }
            }
        }
    }
}
