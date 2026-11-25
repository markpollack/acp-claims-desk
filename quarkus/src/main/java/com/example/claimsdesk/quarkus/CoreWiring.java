package com.example.claimsdesk.quarkus;

import com.agentclientprotocol.sdk.client.AcpSyncClient;
import com.example.claimsdesk.agent.ClaimsAgentProperties;
import com.example.claimsdesk.core.ClaimsDeskCore;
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
 */
@Singleton
class CoreWiring {

    @Produces
    @Singleton
    ClaimsDeskCore claimsDeskCore(EntityManager entityManager, ClaimsAgentProperties properties, Instance<AcpSyncClient> agent) {
        Auditing.currentLogin(CoreWiring::currentLogin);
        return new ClaimsDeskCore(entityManager, BcryptUtil::matches, properties, agent::get);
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
