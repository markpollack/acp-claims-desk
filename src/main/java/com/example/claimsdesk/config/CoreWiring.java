package com.example.claimsdesk.config;

import com.agentclientprotocol.sdk.client.AcpSyncClient;
import com.agentclientprotocol.sdk.identity.AcpSessionAccess;
import com.example.claimsdesk.agent.ClaimsAgentProperties;
import com.example.claimsdesk.core.ClaimsDeskCore;
import com.example.claimsdesk.core.conversation.AgentHandlers;
import com.example.claimsdesk.core.domain.Auditing;
import com.example.claimsdesk.security.SecurityUtils;
import jakarta.persistence.EntityManagerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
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
 *
 * <p>The agent: the SDK's starter serves the shared {@code @AcpAgent} class in process and builds the application's
 * {@link AcpSyncClient} ({@code spring.acp.agent.transport.type: in-process}), and with Spring Security carries the
 * signed-in person of each request to the agent. This class adds the agent's settings, who may act on a conversation's
 * session ({@link ClaimsDeskCore#sessionAccess()}) and the client's {@link AgentHandlers}.
 */
@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(AgentConfig.class)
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

    @Bean
    ClaimsAgentProperties claimsAgentProperties(AgentConfig config) {
        return config.toProperties();
    }

    @Bean
    AcpSessionAccess acpSessionAccess(ClaimsDeskCore core) {
        return core.sessionAccess();
    }

    @Bean
    AgentHandlers agentHandlers(ClaimsDeskCore core) {
        return new AgentHandlers(core);
    }

    /** Ends the open event streams and the conversations' turns before the web server's graceful shutdown. */
    @EventListener(ContextClosedEvent.class)
    public void stop(ContextClosedEvent event) {
        event.getApplicationContext().getBean(ClaimsDeskCore.class).stop();
    }
}
