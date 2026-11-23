package com.example.claimsdesk.config;

import com.agentclientprotocol.sdk.agent.support.AcpAgentSupport;
import com.agentclientprotocol.sdk.client.AcpClient;
import com.agentclientprotocol.sdk.client.AcpSyncClient;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionCancelled;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionOption;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionOptionKind;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionSelected;
import com.agentclientprotocol.sdk.spec.AcpSchema.RequestPermissionRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.RequestPermissionResponse;
import com.agentclientprotocol.sdk.test.InMemoryTransportPair;
import com.example.claimsdesk.agent.ClaimsAgent;
import com.example.claimsdesk.agent.ClaimsAgentProperties;
import com.example.claimsdesk.service.ChatEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * ACP inside the application: the {@link ClaimsAgent} served on one side of an in-process transport pair, and the
 * application's ACP client on the other. The pair comes from the SDK's test artifact; see GAPS.md.
 */
@Configuration
@EnableConfigurationProperties(ClaimsAgentProperties.class)
public class AgentConfiguration {

    private static final Logger LOG = LoggerFactory.getLogger(AgentConfiguration.class);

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
            .requestTimeout(properties.startTimeout())
            .build();
        agent.start();
        return agent;
    }

    @Bean(destroyMethod = "close")
    public AcpSyncClient acpClient(
        AcpAgentSupport acpAgent,
        InMemoryTransportPair pair,
        ChatEvents events,
        ClaimsAgentProperties properties
    ) {
        AcpSyncClient client = AcpClient.sync(pair.clientTransport())
            .requestTimeout(properties.startTimeout())
            .sessionUpdateHandler(events::update)
            .requestPermissionHandler(request -> answer(request, properties.permissionAnswer(), events))
            .build();
        client.initialize();
        return client;
    }

    /**
     * Answers a permission request until the people in the conversation can (step 4): with the configured answer,
     * {@code reject} unless set otherwise, and shows the request and the answer in the conversation.
     */
    private static RequestPermissionResponse answer(RequestPermissionRequest request, String policy, ChatEvents events) {
        PermissionOptionKind kind = "allow".equals(policy) ? PermissionOptionKind.ALLOW_ONCE : PermissionOptionKind.REJECT_ONCE;
        PermissionOption option = request
            .options()
            .stream()
            .filter(o -> kind.equals(o.kind()))
            .findFirst()
            .orElse(null);
        String title = request.toolCall().title();
        LOG.info("Permission asked in {} for {} ({}): answered {}", request.sessionId(), title, request.toolCall().rawInput(), kind);
        events.permission(request.sessionId(), title, option == null ? "cancelled" : option.name());
        return new RequestPermissionResponse(option == null ? new PermissionCancelled() : new PermissionSelected(option.optionId()));
    }
}
