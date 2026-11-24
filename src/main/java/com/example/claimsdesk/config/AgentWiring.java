package com.example.claimsdesk.config;

import com.agentclientprotocol.sdk.agent.support.resolver.ArgumentResolver;
import com.agentclientprotocol.sdk.client.AcpClient;
import com.agentclientprotocol.sdk.client.AcpSyncClient;
import com.agentclientprotocol.sdk.spec.AcpAgentTransport;
import com.agentclientprotocol.sdk.test.InMemoryTransportPair;
import com.example.claimsdesk.agent.ActorResolver;
import com.example.claimsdesk.agent.ClaimsAgent;
import com.example.claimsdesk.agent.ClaimsAgentProperties;
import com.example.claimsdesk.service.ChatEvents;
import com.example.claimsdesk.service.PermissionDesk;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.env.Environment;

/**
 * ACP inside the application, on Spring Boot. The SDK's starter serves the shared {@link ClaimsAgent} (it is
 * {@code @AcpAgent}) on the agent side of an in-process transport pair, with the {@link ActorResolver}. The
 * application's ACP client is on the other side, and streams the agent's updates to the chat ({@link ChatEvents},
 * {@link PermissionDesk}).
 */
@Configuration(proxyBeanMethods = false)
class AgentWiring {

    @Bean
    ClaimsAgentProperties claimsAgentProperties(Environment environment) {
        return Binder.get(environment).bindOrCreate("claims-desk.agent", ClaimsAgentProperties.class);
    }

    /** Closing it stops every Claude Code process still running. */
    @Bean
    ClaimsAgent claimsAgent(ClaimsAgentProperties properties) {
        return new ClaimsAgent(properties);
    }

    @Bean
    InMemoryTransportPair transportPair() {
        return InMemoryTransportPair.create();
    }

    /** Replaces the starter's stdio transport: the agent is served in process. */
    @Bean
    AcpAgentTransport agentTransport(InMemoryTransportPair pair) {
        return pair.agentTransport();
    }

    @Bean
    ArgumentResolver actorResolver() {
        return new ActorResolver();
    }

    /** The application's ACP client. Made on first use, after the agent has started. */
    @Bean
    @Lazy
    AcpSyncClient acpClient(InMemoryTransportPair pair, ChatEvents events, PermissionDesk permissions, ClaimsAgentProperties properties) {
        AcpSyncClient client = AcpClient.sync(pair.clientTransport())
            .requestTimeout(properties.turnTimeout())
            .sessionUpdateHandler(events::update)
            .requestPermissionHandler(permissions::ask)
            .build();
        client.initialize();
        return client;
    }
}
