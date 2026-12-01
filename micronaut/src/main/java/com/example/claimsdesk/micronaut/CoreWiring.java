package com.example.claimsdesk.micronaut;

import com.agentclientprotocol.sdk.client.AcpSyncClient;
import com.agentclientprotocol.sdk.identity.AcpSessionAccess;
import com.example.claimsdesk.agent.ClaimsAgentProperties;
import com.example.claimsdesk.core.ClaimsDeskCore;
import com.example.claimsdesk.core.conversation.AgentHandlers;
import com.example.claimsdesk.core.domain.Auditing;
import io.micronaut.context.BeanProvider;
import io.micronaut.context.annotation.Bean;
import io.micronaut.context.annotation.Factory;
import io.micronaut.security.utils.SecurityService;
import jakarta.inject.Singleton;
import jakarta.persistence.EntityManager;
import org.mindrot.jbcrypt.BCrypt;

/**
 * The portable core ({@link ClaimsDeskCore}) on Micronaut: made once, from micronaut-hibernate-jpa's
 * {@code EntityManager} (the current transaction's session), BCrypt and the agent's settings. The endpoints declare
 * the transactions with Micronaut's {@code @Transactional}.
 *
 * <p>The agent: the SDK's integration serves the shared {@code @AcpAgent} class in process and builds the
 * application's {@link AcpSyncClient} ({@code acp.agent.transport.type=in-process}), and with micronaut-security
 * carries the signed-in person of each request to the agent. This class adds the agent's settings, who may act on a
 * conversation's session ({@link ClaimsDeskCore#sessionAccess()}) and the client's {@link AgentHandlers}.
 */
@Factory
class CoreWiring {

    /** The audit columns' who: the signed-in person's login, or {@code system}. Ended as the app shuts down. */
    @Singleton
    @Bean(preDestroy = "stop")
    ClaimsDeskCore claimsDeskCore(
        EntityManager entityManager,
        ClaimsAgentProperties properties,
        BeanProvider<AcpSyncClient> agent,
        SecurityService security
    ) {
        Auditing.currentLogin(security::username);
        return new ClaimsDeskCore(entityManager, (password, hash) -> hash != null && BCrypt.checkpw(password, hash), properties, agent::get);
    }

    @Singleton
    ClaimsAgentProperties claimsAgentProperties(AgentConfig config) {
        return config.toProperties();
    }

    @Singleton
    AcpSessionAccess acpSessionAccess(ClaimsDeskCore core) {
        return core.sessionAccess();
    }

    @Singleton
    AgentHandlers agentHandlers(ClaimsDeskCore core) {
        return new AgentHandlers(core);
    }
}
