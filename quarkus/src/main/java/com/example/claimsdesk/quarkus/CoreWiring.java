package com.example.claimsdesk.quarkus;

import com.agentclientprotocol.sdk.client.AcpSyncClient;
import com.example.claimsdesk.agent.ClaimsAgentProperties;
import com.example.claimsdesk.core.ClaimsDeskCore;
import com.example.claimsdesk.core.Transactions;
import com.example.claimsdesk.core.domain.Auditing;
import com.example.claimsdesk.core.domain.User;
import com.example.claimsdesk.core.users.AccountMail;
import com.example.claimsdesk.core.users.PasswordHasher;
import io.quarkus.arc.Arc;
import io.quarkus.elytron.security.common.BcryptUtil;
import io.quarkus.narayana.jta.QuarkusTransaction;
import io.quarkus.runtime.ShutdownEvent;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.enterprise.event.Observes;
import jakarta.enterprise.inject.Instance;
import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;
import jakarta.persistence.EntityManager;
import java.util.Optional;
import java.util.function.Supplier;

/**
 * The portable core ({@link ClaimsDeskCore}) on Quarkus: made once, from Hibernate ORM's {@code EntityManager} (a
 * proxy bound to the current JTA transaction), BCrypt and the agent's settings. The endpoints declare the
 * transactions ({@code @Transactional}); Quarkus adds only the audit's current login and the shutdown.
 */
@Singleton
class CoreWiring {

    /**
     * Temporary, until the integration removes {@link Transactions} from the core: joins the transaction an endpoint
     * opened, and opens one only where no endpoint is the caller, on the agent's threads (the end of a turn records the
     * allowed draft; a permission request reads the claim).
     */
    private static final Transactions TRANSACTIONS = new Transactions() {
        @Override
        public <T> T write(Supplier<T> work) {
            return QuarkusTransaction.joiningExisting().call(work::get);
        }

        @Override
        public <T> T read(Supplier<T> work) {
            return write(work);
        }
    };

    /** BCrypt, strength 10: the same {@code $2a$10$...} hashes as the Spring Boot app's. */
    static final PasswordHasher PASSWORDS = new PasswordHasher() {
        @Override
        public String encode(String rawPassword) {
            return BcryptUtil.bcryptHash(rawPassword, 10);
        }

        @Override
        public boolean matches(String rawPassword, String hash) {
            return BcryptUtil.matches(rawPassword, hash);
        }
    };

    /** Temporary, until the integration removes the account e-mails from the core: there is no mail. */
    private static final AccountMail NO_MAIL = new AccountMail() {
        @Override
        public void sendActivationEmail(User user) {}

        @Override
        public void sendCreationEmail(User user) {}

        @Override
        public void sendPasswordResetMail(User user) {}
    };

    @Produces
    @Singleton
    ClaimsDeskCore claimsDeskCore(EntityManager entityManager, ClaimsAgentProperties properties, Instance<AcpSyncClient> agent) {
        Auditing.currentLogin(CoreWiring::currentLogin);
        return new ClaimsDeskCore(entityManager, TRANSACTIONS, PASSWORDS, NO_MAIL, properties, agent::get);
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
