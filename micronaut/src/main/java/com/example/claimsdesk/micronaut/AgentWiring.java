package com.example.claimsdesk.micronaut;

import com.agentclientprotocol.sdk.agent.support.resolver.ArgumentResolver;
import com.agentclientprotocol.sdk.agent.transport.InMemoryTransportPair;
import com.agentclientprotocol.sdk.client.AcpClient;
import com.agentclientprotocol.sdk.client.AcpSyncClient;
import com.agentclientprotocol.sdk.spec.AcpAgentTransport;
import com.example.claimsdesk.agent.ActorResolver;
import com.example.claimsdesk.agent.ClaimsAgent;
import com.example.claimsdesk.agent.ClaimsAgentProperties;
import com.example.claimsdesk.core.conversation.ChatEvents;
import io.micronaut.context.annotation.Bean;
import io.micronaut.context.annotation.Factory;
import jakarta.inject.Singleton;

/**
 * ACP inside the application, on Micronaut. The SDK's integration serves the shared {@link ClaimsAgent} (it is
 * {@code @AcpAgent}) on the agent side of an in-process transport pair, with the {@link ActorResolver}. The
 * application's ACP client is on the other side: its session updates go to the conversation's events
 * ({@link ChatEvents}), and its permission requests, which read and write the database, to {@link AgentCallbacks}.
 */
@Factory
class AgentWiring {

    @Singleton
    ClaimsAgentProperties claimsAgentProperties(AgentConfig config) {
        return config.toProperties();
    }

    /** Closing it stops every Claude Code process still running. */
    @Singleton
    @Bean(preDestroy = "close")
    ClaimsAgent claimsAgent(ClaimsAgentProperties properties) {
        return new ClaimsAgent(properties);
    }

    @Singleton
    InMemoryTransportPair transportPair() {
        return InMemoryTransportPair.create();
    }

    /** Replaces the integration's stdio transport: the agent is served in process. */
    @Singleton
    AcpAgentTransport agentTransport(InMemoryTransportPair pair) {
        return pair.agentTransport();
    }

    @Singleton
    ArgumentResolver actorResolver() {
        return new ActorResolver();
    }

    /** The application's ACP client. Made on first use, after the agent has started. */
    @Singleton
    @Bean(preDestroy = "close")
    AcpSyncClient acpClient(InMemoryTransportPair pair, ChatEvents events, AgentCallbacks callbacks, ClaimsAgentProperties properties) {
        AcpSyncClient client = AcpClient.sync(pair.clientTransport())
            .requestTimeout(properties.turnTimeout())
            .sessionUpdateHandler(events::update)
            .requestPermissionHandler(callbacks::ask)
            .build();
        client.initialize();
        return client;
    }
}
