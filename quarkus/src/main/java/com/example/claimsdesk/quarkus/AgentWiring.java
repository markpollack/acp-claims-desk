package com.example.claimsdesk.quarkus;

import com.agentclientprotocol.sdk.agent.support.resolver.ArgumentResolver;
import com.agentclientprotocol.sdk.agent.transport.InMemoryTransportPair;
import com.agentclientprotocol.sdk.client.AcpClient;
import com.agentclientprotocol.sdk.client.AcpSyncClient;
import com.agentclientprotocol.sdk.spec.AcpAgentTransport;
import com.example.claimsdesk.agent.ActorResolver;
import com.example.claimsdesk.agent.ClaimsAgent;
import com.example.claimsdesk.agent.ClaimsAgentProperties;
import io.quarkus.runtime.ShutdownEvent;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.inject.Disposes;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;

/**
 * ACP inside the application, on Quarkus. The SDK's extension serves the shared {@link ClaimsAgent} (it is
 * {@code @AcpAgent}) on the agent side of an in-process transport pair, with the {@link ActorResolver}. The
 * application's ACP client is on the other side, and streams the agent's updates to the chat ({@link Chat}).
 */
@Singleton
class AgentWiring {

    @Produces
    @Singleton
    ClaimsAgentProperties claimsAgentProperties(AgentConfig config) {
        return config.toProperties();
    }

    /** The extension makes the agent a bean. Closing it stops every Claude Code process still running. */
    void closeAgent(@Observes ShutdownEvent event, ClaimsAgent agent) {
        agent.close();
    }

    @Produces
    @Singleton
    InMemoryTransportPair transportPair() {
        return InMemoryTransportPair.create();
    }

    /** Replaces the extension's stdio transport: the agent is served in process. */
    @Produces
    @Singleton
    AcpAgentTransport agentTransport(InMemoryTransportPair pair) {
        return pair.agentTransport();
    }

    @Produces
    @Singleton
    ArgumentResolver actorResolver() {
        return new ActorResolver();
    }

    /** The application's ACP client. Made on first use, after the agent has started. */
    @Produces
    @Singleton
    AcpSyncClient acpClient(InMemoryTransportPair pair, Chat chat, ClaimsAgentProperties properties) {
        AcpSyncClient client = AcpClient.sync(pair.clientTransport())
            .requestTimeout(properties.turnTimeout())
            .sessionUpdateHandler(chat::update)
            .requestPermissionHandler(chat::refuse)
            .build();
        client.initialize();
        return client;
    }

    void closeClient(@Disposes AcpSyncClient client) {
        client.close();
    }
}
