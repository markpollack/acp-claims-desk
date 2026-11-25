package com.example.claimsdesk.micronaut;

import com.agentclientprotocol.sdk.spec.AcpSchema.RequestPermissionRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.RequestPermissionResponse;
import com.example.claimsdesk.core.conversation.PermissionDesk;
import io.micronaut.transaction.TransactionDefinition;
import io.micronaut.transaction.annotation.Transactional;
import jakarta.inject.Singleton;

/**
 * What the ACP client calls off any request thread and that touches the database, in a transaction: the agent's
 * permission requests ({@link PermissionDesk#ask}), which read the claim and record the allowed draft before an
 * approval request is shown. The session updates touch no database and go to the core directly.
 */
@Singleton
class AgentCallbacks {

    private final PermissionDesk permissionDesk;

    AgentCallbacks(PermissionDesk permissionDesk) {
        this.permissionDesk = permissionDesk;
    }

    /**
     * Its own transaction: the SDK's handler thread can carry, by context propagation, the finished transaction of the
     * request that started the turn, which a joining transaction would reuse after its session has closed.
     */
    @Transactional(propagation = TransactionDefinition.Propagation.REQUIRES_NEW)
    RequestPermissionResponse ask(RequestPermissionRequest request) {
        return permissionDesk.ask(request);
    }
}
