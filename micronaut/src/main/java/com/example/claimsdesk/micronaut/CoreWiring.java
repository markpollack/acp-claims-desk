package com.example.claimsdesk.micronaut;

import com.agentclientprotocol.sdk.client.AcpSyncClient;
import com.example.claimsdesk.agent.ClaimsAgentProperties;
import com.example.claimsdesk.core.ClaimsDeskCore;
import com.example.claimsdesk.core.Transactions;
import com.example.claimsdesk.core.claims.ClaimDecisionService;
import com.example.claimsdesk.core.claims.ClaimParticularsService;
import com.example.claimsdesk.core.claims.ClaimService;
import com.example.claimsdesk.core.conversation.ChatEvents;
import com.example.claimsdesk.core.conversation.ChatService;
import com.example.claimsdesk.core.conversation.PermissionDesk;
import com.example.claimsdesk.core.conversation.PersonEvents;
import com.example.claimsdesk.core.conversation.WaitingList;
import com.example.claimsdesk.core.domain.Auditing;
import com.example.claimsdesk.core.domain.User;
import com.example.claimsdesk.core.users.AccountMail;
import com.example.claimsdesk.core.users.AccountService;
import com.example.claimsdesk.core.users.PasswordHasher;
import com.example.claimsdesk.core.users.UserService;
import io.micronaut.context.BeanProvider;
import io.micronaut.context.annotation.Bean;
import io.micronaut.context.annotation.Factory;
import io.micronaut.security.utils.SecurityService;
import jakarta.inject.Singleton;
import jakarta.persistence.EntityManager;
import java.util.function.Supplier;
import org.mindrot.jbcrypt.BCrypt;

/**
 * The portable core ({@link ClaimsDeskCore}) on Micronaut: made once, from micronaut-hibernate-jpa's
 * {@code EntityManager} (the current transaction's session), BCrypt and the agent's settings, and the parts the
 * endpoints use declared as beans. The transactions are declared with {@code @Transactional} on the endpoints and on
 * {@link AgentCallbacks}.
 */
@Factory
class CoreWiring {

    /**
     * Temporary, until the integration removes the core's {@code Transactions}: runs the work in whatever transaction
     * the caller opened with {@code @Transactional}.
     */
    private static final Transactions CALLERS_TRANSACTION = new Transactions() {
        @Override
        public <T> T write(Supplier<T> work) {
            return work.get();
        }

        @Override
        public <T> T read(Supplier<T> work) {
            return work.get();
        }
    };

    /** Temporary, until the integration removes the account e-mails: sends nothing. */
    private static final AccountMail NO_MAIL = new AccountMail() {
        @Override
        public void sendActivationEmail(User user) {}

        @Override
        public void sendCreationEmail(User user) {}

        @Override
        public void sendPasswordResetMail(User user) {}
    };

    /** BCrypt, strength 10: the stored {@code $2a$10$...} hashes. */
    @Singleton
    PasswordHasher passwordHasher() {
        return new PasswordHasher() {
            @Override
            public String encode(String rawPassword) {
                return BCrypt.hashpw(rawPassword, BCrypt.gensalt(10));
            }

            @Override
            public boolean matches(String rawPassword, String hash) {
                return hash != null && BCrypt.checkpw(rawPassword, hash);
            }
        };
    }

    /** The audit columns' who: the signed-in person's login, or {@code system}. Ended as the app shuts down. */
    @Singleton
    @Bean(preDestroy = "stop")
    ClaimsDeskCore claimsDeskCore(
        EntityManager entityManager,
        PasswordHasher passwordHasher,
        ClaimsAgentProperties properties,
        BeanProvider<AcpSyncClient> agent,
        SecurityService security
    ) {
        Auditing.currentLogin(security::username);
        return new ClaimsDeskCore(RowLimitInMemory.of(entityManager), CALLERS_TRANSACTION, passwordHasher, NO_MAIL, properties, agent::get);
    }

    // The core's parts the endpoints and the ACP wiring use, as beans

    @Singleton
    UserService userService(ClaimsDeskCore core) {
        return core.userService();
    }

    @Singleton
    AccountService accountService(ClaimsDeskCore core) {
        return core.accountService();
    }

    @Singleton
    ClaimService claimService(ClaimsDeskCore core) {
        return core.claimService();
    }

    @Singleton
    ClaimDecisionService claimDecisionService(ClaimsDeskCore core) {
        return core.claimDecisionService();
    }

    @Singleton
    ClaimParticularsService claimParticularsService(ClaimsDeskCore core) {
        return core.claimParticularsService();
    }

    @Singleton
    ChatEvents chatEvents(ClaimsDeskCore core) {
        return core.chatEvents();
    }

    @Singleton
    PersonEvents personEvents(ClaimsDeskCore core) {
        return core.personEvents();
    }

    @Singleton
    PermissionDesk permissionDesk(ClaimsDeskCore core) {
        return core.permissionDesk();
    }

    @Singleton
    ChatService chatService(ClaimsDeskCore core) {
        return core.chatService();
    }

    @Singleton
    WaitingList waitingList(ClaimsDeskCore core) {
        return core.waitingList();
    }
}
