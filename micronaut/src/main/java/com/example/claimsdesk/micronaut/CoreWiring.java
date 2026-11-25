package com.example.claimsdesk.micronaut;

import com.agentclientprotocol.sdk.client.AcpSyncClient;
import com.example.claimsdesk.agent.ClaimsAgentProperties;
import com.example.claimsdesk.core.ClaimsDeskCore;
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
}
