package com.example.claimsdesk.config;

import com.agentclientprotocol.sdk.agent.support.AcpAgentSupport;
import com.agentclientprotocol.sdk.client.AcpClient;
import com.agentclientprotocol.sdk.client.AcpSyncClient;
import com.agentclientprotocol.sdk.test.InMemoryTransportPair;
import com.example.claimsdesk.agent.ActorResolver;
import com.example.claimsdesk.agent.ClaimsAgent;
import com.example.claimsdesk.agent.ClaimsAgentProperties;
import com.example.claimsdesk.service.ChatEvents;
import com.example.claimsdesk.service.PermissionDesk;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

/**
 * ACP inside the application: the {@link ClaimsAgent} served on one side of an in-process transport pair, and the
 * application's ACP client on the other. The client streams the agent's updates to the browser ({@link ChatEvents})
 * and hands its permission requests to the people in the conversation ({@link PermissionDesk}). The pair comes from
 * the SDK's test artifact; see GAPS.md.
 */
@Configuration
public class AgentConfiguration {

    /** The agent's settings, a plain record shared with the other apps, bound from {@code claims-desk.agent.*}. */
    @Bean
    public ClaimsAgentProperties claimsAgentProperties(Environment environment) {
        return Binder.get(environment).bindOrCreate("claims-desk.agent", ClaimsAgentProperties.class);
    }

    @Bean
    public ClaimsAgent claimsAgent(ClaimsAgentProperties properties) {
        return new ClaimsAgent(properties);
    }

    @Bean
    public InMemoryTransportPair acpTransportPair() {
        return InMemoryTransportPair.create();
    }

    @Bean(destroyMethod = "close")
    public AcpAgentSupport acpAgent(ClaimsAgent claimsAgent, InMemoryTransportPair pair, ClaimsAgentProperties properties) {
        AcpAgentSupport agent = AcpAgentSupport.create(claimsAgent)
            .transport(pair.agentTransport())
            .argumentResolver(new ActorResolver())
            .requestTimeout(properties.turnTimeout())
            .build();
        agent.start();
        return agent;
    }

    @Bean(destroyMethod = "close")
    public AcpSyncClient acpClient(
        AcpAgentSupport acpAgent,
        InMemoryTransportPair pair,
        ChatEvents events,
        PermissionDesk permissions,
        ClaimsAgentProperties properties
    ) {
        AcpSyncClient client = AcpClient.sync(pair.clientTransport())
            .requestTimeout(properties.turnTimeout())
            .sessionUpdateHandler(events::update)
            .requestPermissionHandler(permissions::ask)
            .build();
        client.initialize();
        return client;
    }
}
