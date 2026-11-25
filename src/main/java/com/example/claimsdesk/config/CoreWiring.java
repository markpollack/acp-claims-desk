package com.example.claimsdesk.config;

import com.agentclientprotocol.sdk.client.AcpSyncClient;
import com.example.claimsdesk.agent.ClaimsAgentProperties;
import com.example.claimsdesk.core.ClaimsDeskCore;
import com.example.claimsdesk.core.domain.Auditing;
import com.example.claimsdesk.security.SecurityUtils;
import jakarta.persistence.EntityManagerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

/**
 * The portable core ({@link ClaimsDeskCore}) on Spring Boot: made once, from Spring's shared {@code EntityManager}
 * (bound to the current transaction), BCrypt and the agent's settings. The endpoints declare the transactions with
 * Spring's {@code @Transactional}; Spring adds only the audit's current login and the shutdown.
 */
@Configuration(proxyBeanMethods = false)
public class CoreWiring {

    /** The audit columns' who: the authenticated principal's login, or {@code system}. */
    @Bean
    ClaimsDeskCore claimsDeskCore(EntityManagerFactory entityManagerFactory, ClaimsAgentProperties properties, ObjectProvider<AcpSyncClient> agent) {
        Auditing.currentLogin(SecurityUtils::getCurrentUserLogin);
        return new ClaimsDeskCore(
            SharedEntityManagerCreator.createSharedEntityManager(entityManagerFactory),
            new BCryptPasswordEncoder()::matches,
            properties,
            agent::getObject
        );
    }

    /** Ends the open event streams and the conversations' turns before the web server's graceful shutdown. */
    @EventListener(ContextClosedEvent.class)
    public void stop(ContextClosedEvent event) {
        event.getApplicationContext().getBean(ClaimsDeskCore.class).stop();
    }
}
