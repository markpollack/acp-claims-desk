package com.example.claimsdesk.core.conversation;

import com.agentclientprotocol.sdk.integration.AcpPermissionHandler;
import com.agentclientprotocol.sdk.integration.AcpSessionUpdateHandler;
import com.agentclientprotocol.sdk.spec.AcpSchema.RequestPermissionRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.RequestPermissionResponse;
import com.agentclientprotocol.sdk.spec.AcpSchema.SessionNotification;
import com.example.claimsdesk.core.ClaimsDeskCore;

/**
 * What the agent sends the application's in-process ACP client: its session updates go to the conversations' event
 * streams ({@link ChatEvents}) and its permission requests to the people ({@link PermissionDesk}). Neither touches the
 * database. Each application declares one as a bean; the SDK's framework integration gives it to the client.
 */
public final class AgentHandlers implements AcpSessionUpdateHandler, AcpPermissionHandler {

    private final ChatEvents chatEvents;
    private final PermissionDesk permissionDesk;

    public AgentHandlers(ClaimsDeskCore core) {
        this.chatEvents = core.chatEvents();
        this.permissionDesk = core.permissionDesk();
    }

    @Override
    public void onSessionUpdate(SessionNotification notification) {
        chatEvents.update(notification);
    }

    @Override
    public RequestPermissionResponse onPermissionRequest(RequestPermissionRequest request) {
        return permissionDesk.ask(request);
    }
}
