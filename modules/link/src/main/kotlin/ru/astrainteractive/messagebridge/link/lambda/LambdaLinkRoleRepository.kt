package ru.astrainteractive.messagebridge.link.lambda

import ru.astrainteractive.messagebridge.link.api.LinkRoleAdder
import ru.astrainteractive.messagebridge.link.api.LinkRoleRepository
import ru.astrainteractive.messagebridge.link.api.LinkedRoleRemover
import java.util.UUID

internal class LambdaLinkRoleRepository(
    private val addLinkRole: LinkRoleAdder,
    private val removeLinkedRole: LinkedRoleRemover
) : LinkRoleRepository {
    override fun addLinkRole(uuid: UUID) {
        addLinkRole.invoke(uuid)
    }

    override fun removeLinkedRole(uuid: UUID) {
        removeLinkedRole.invoke(uuid)
    }
}
