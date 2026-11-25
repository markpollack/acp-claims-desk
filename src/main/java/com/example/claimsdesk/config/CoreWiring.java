package com.example.claimsdesk.config;

import com.agentclientprotocol.sdk.client.AcpSyncClient;
import com.example.claimsdesk.agent.ClaimsAgentProperties;
import com.example.claimsdesk.core.ClaimsDeskCore;
import com.example.claimsdesk.core.Transactions;
import com.example.claimsdesk.core.claims.ClaimAccess;
import com.example.claimsdesk.core.claims.ClaimDecisionService;
import com.example.claimsdesk.core.claims.ClaimParticularsService;
import com.example.claimsdesk.core.claims.ClaimService;
import com.example.claimsdesk.core.conversation.ChatEvents;
import com.example.claimsdesk.core.conversation.ChatService;
import com.example.claimsdesk.core.conversation.PermissionDesk;
import com.example.claimsdesk.core.conversation.PersonEvents;
import com.example.claimsdesk.core.conversation.WaitingList;
import com.example.claimsdesk.core.data.AuthorityRepository;
import com.example.claimsdesk.core.data.ClaimNoteRepository;
import com.example.claimsdesk.core.data.ClaimRepository;
import com.example.claimsdesk.core.data.ConversationRepository;
import com.example.claimsdesk.core.data.CoverageRepository;
import com.example.claimsdesk.core.data.EvidenceRepository;
import com.example.claimsdesk.core.data.PolicyHolderRepository;
import com.example.claimsdesk.core.data.PolicyRepository;
import com.example.claimsdesk.core.data.UserRepository;
import com.example.claimsdesk.core.domain.Auditing;
import com.example.claimsdesk.core.entities.ClaimNoteService;
import com.example.claimsdesk.core.entities.ConversationService;
import com.example.claimsdesk.core.entities.CoverageService;
import com.example.claimsdesk.core.entities.EvidenceService;
import com.example.claimsdesk.core.entities.PolicyHolderService;
import com.example.claimsdesk.core.entities.PolicyService;
import com.example.claimsdesk.core.users.AccountMail;
import com.example.claimsdesk.core.users.AccountService;
import com.example.claimsdesk.core.users.AuthorityService;
import com.example.claimsdesk.core.users.PasswordHasher;
import com.example.claimsdesk.core.users.UserManagement;
import com.example.claimsdesk.core.users.UserService;
import com.example.claimsdesk.security.SecurityUtils;
import jakarta.persistence.EntityManagerFactory;
import java.util.function.Supplier;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import org.springframework.orm.jpa.SharedEntityManagerCreator;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The portable core ({@link ClaimsDeskCore}) on Spring Boot: made once, from Spring's {@code EntityManager},
 * transactions, password encoder and mail, and each of its parts declared as a bean. Spring adds only what is Spring's:
 * the transactions ({@link #transactions}), the audit's current login, the nightly clean-up and the shutdown.
 */
@Configuration(proxyBeanMethods = false)
public class CoreWiring {

    @Bean
    Transactions transactions(PlatformTransactionManager transactionManager) {
        TransactionTemplate write = new TransactionTemplate(transactionManager);
        TransactionTemplate read = new TransactionTemplate(transactionManager);
        read.setReadOnly(true);
        return new Transactions() {
            @Override
            public <T> T write(Supplier<T> work) {
                return write.execute(status -> work.get());
            }

            @Override
            public <T> T read(Supplier<T> work) {
                return read.execute(status -> work.get());
            }
        };
    }

    @Bean
    PasswordHasher passwordHasher(PasswordEncoder encoder) {
        return new PasswordHasher() {
            @Override
            public String encode(String rawPassword) {
                return encoder.encode(rawPassword);
            }

            @Override
            public boolean matches(String rawPassword, String hash) {
                return encoder.matches(rawPassword, hash);
            }
        };
    }

    /** The audit columns' who: the authenticated principal's login, or {@code system}. */
    @Bean
    ClaimsDeskCore claimsDeskCore(
        EntityManagerFactory entityManagerFactory,
        Transactions transactions,
        PasswordHasher passwordHasher,
        AccountMail mail,
        ClaimsAgentProperties properties,
        ObjectProvider<AcpSyncClient> agent
    ) {
        Auditing.currentLogin(SecurityUtils::getCurrentUserLogin);
        return new ClaimsDeskCore(
            SharedEntityManagerCreator.createSharedEntityManager(entityManagerFactory),
            transactions,
            passwordHasher,
            mail,
            properties,
            agent::getObject
        );
    }

    /** Ends the open event streams and the conversations' turns before the web server's graceful shutdown. */
    @EventListener(ContextClosedEvent.class)
    public void stop(ContextClosedEvent event) {
        event.getApplicationContext().getBean(ClaimsDeskCore.class).stop();
    }

    @Bean
    UserCleanup userCleanup(UserService userService) {
        return new UserCleanup(userService);
    }

    /** Deletes the registrations never activated, every night at 01:00. */
    public static class UserCleanup {

        private final UserService userService;

        UserCleanup(UserService userService) {
            this.userService = userService;
        }

        @Scheduled(cron = "0 0 1 * * ?")
        public void removeNotActivatedUsers() {
            userService.removeNotActivatedUsers();
        }
    }

    // The core's parts, as beans

    @Bean
    AuthorityRepository authorityRepository(ClaimsDeskCore core) {
        return core.authorityRepository();
    }

    @Bean
    UserRepository userRepository(ClaimsDeskCore core) {
        return core.userRepository();
    }

    @Bean
    PolicyHolderRepository policyHolderRepository(ClaimsDeskCore core) {
        return core.policyHolderRepository();
    }

    @Bean
    PolicyRepository policyRepository(ClaimsDeskCore core) {
        return core.policyRepository();
    }

    @Bean
    CoverageRepository coverageRepository(ClaimsDeskCore core) {
        return core.coverageRepository();
    }

    @Bean
    ClaimRepository claimRepository(ClaimsDeskCore core) {
        return core.claimRepository();
    }

    @Bean
    EvidenceRepository evidenceRepository(ClaimsDeskCore core) {
        return core.evidenceRepository();
    }

    @Bean
    ClaimNoteRepository claimNoteRepository(ClaimsDeskCore core) {
        return core.claimNoteRepository();
    }

    @Bean
    ConversationRepository conversationRepository(ClaimsDeskCore core) {
        return core.conversationRepository();
    }

    @Bean
    UserService userService(ClaimsDeskCore core) {
        return core.userService();
    }

    @Bean
    AccountService accountService(ClaimsDeskCore core) {
        return core.accountService();
    }

    @Bean
    UserManagement userManagement(ClaimsDeskCore core) {
        return core.userManagement();
    }

    @Bean
    AuthorityService authorityService(ClaimsDeskCore core) {
        return core.authorityService();
    }

    @Bean
    ClaimAccess claimAccess(ClaimsDeskCore core) {
        return core.claimAccess();
    }

    @Bean
    ClaimService claimService(ClaimsDeskCore core) {
        return core.claimService();
    }

    @Bean
    ClaimDecisionService claimDecisionService(ClaimsDeskCore core) {
        return core.claimDecisionService();
    }

    @Bean
    ClaimParticularsService claimParticularsService(ClaimsDeskCore core) {
        return core.claimParticularsService();
    }

    @Bean
    PolicyHolderService policyHolderService(ClaimsDeskCore core) {
        return core.policyHolderService();
    }

    @Bean
    PolicyService policyService(ClaimsDeskCore core) {
        return core.policyService();
    }

    @Bean
    CoverageService coverageService(ClaimsDeskCore core) {
        return core.coverageService();
    }

    @Bean
    EvidenceService evidenceService(ClaimsDeskCore core) {
        return core.evidenceService();
    }

    @Bean
    ClaimNoteService claimNoteService(ClaimsDeskCore core) {
        return core.claimNoteService();
    }

    @Bean
    ConversationService conversationService(ClaimsDeskCore core) {
        return core.conversationService();
    }

    @Bean
    ChatEvents chatEvents(ClaimsDeskCore core) {
        return core.chatEvents();
    }

    @Bean
    PersonEvents personEvents(ClaimsDeskCore core) {
        return core.personEvents();
    }

    @Bean
    PermissionDesk permissionDesk(ClaimsDeskCore core) {
        return core.permissionDesk();
    }

    @Bean
    ChatService chatService(ClaimsDeskCore core) {
        return core.chatService();
    }

    @Bean
    WaitingList waitingList(ClaimsDeskCore core) {
        return core.waitingList();
    }
}
