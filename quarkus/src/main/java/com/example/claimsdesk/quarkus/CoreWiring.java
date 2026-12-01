package com.example.claimsdesk.quarkus;

import com.agentclientprotocol.sdk.client.AcpSyncClient;
import com.agentclientprotocol.sdk.identity.AcpSessionAccess;
import com.example.claimsdesk.agent.ClaimsAgentProperties;
import com.example.claimsdesk.core.ClaimsDeskCore;
import com.example.claimsdesk.core.conversation.AgentHandlers;
import com.example.claimsdesk.core.domain.Auditing;
import io.quarkus.arc.Arc;
import io.quarkus.elytron.security.common.BcryptUtil;
import io.quarkus.runtime.ShutdownEvent;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.inject.Instance;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;
import jakarta.persistence.EntityManager;
import java.util.Optional;

/**
 * The portable core ({@link ClaimsDeskCore}) on Quarkus: made once, from Hibernate ORM's {@code EntityManager} (a
 * proxy bound to the current JTA transaction), BCrypt and the agent's settings. The endpoints declare the
 * transactions ({@code @Transactional}); Quarkus adds only the audit's current login and the shutdown.
 *
 * <p>The agent: the SDK's extension serves the shared {@code @AcpAgent} class in process and builds the application's
 * {@link AcpSyncClient} ({@code quarkus.acp.agent.transport.type=in-process}), and with Quarkus security carries the
 * signed-in person of each request to the agent. This class adds the agent's settings, who may act on a conversation's
 * session ({@link ClaimsDeskCore#sessionAccess()}) and the client's {@link AgentHandlers}.
 */
@Singleton
class CoreWiring {

    @Produces
    @Singleton
    ClaimsDeskCore claimsDeskCore(EntityManager entityManager, ClaimsAgentProperties properties, Instance<AcpSyncClient> agent) {
        Auditing.currentLogin(CoreWiring::currentLogin);
        return new ClaimsDeskCore(entityManager, BcryptUtil::matches, properties, agent::get);
    }

    @Produces
    @Singleton
    ClaimsAgentProperties claimsAgentProperties(AgentConfig config) {
        return config.toProperties();
    }

    @Produces
    @Singleton
    AcpSessionAccess acpSessionAccess(ClaimsDeskCore core) {
        return core.sessionAccess();
    }

    @Produces
    @Singleton
    AgentHandlers agentHandlers(ClaimsDeskCore core) {
        return new AgentHandlers(core);
    }

    /** Ends the open event streams and the conversations' turns as the application shuts down. */
    void stop(@Observes ShutdownEvent event, ClaimsDeskCore core) {
        core.stop();
    }

    /** The audit columns' who: the signed-in person of the current request, or none (the core writes {@code system}). */
    private static Optional<String> currentLogin() {
        if (!Arc.container().requestContext().isActive()) {
            return Optional.empty();
        }
        SecurityIdentity identity = Arc.container().instance(SecurityIdentity.class).get();
        return identity.isAnonymous() ? Optional.empty() : Optional.of(identity.getPrincipal().getName());
    }
}
