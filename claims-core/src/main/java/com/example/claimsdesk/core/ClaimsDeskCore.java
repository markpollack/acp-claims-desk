package com.example.claimsdesk.core;

import com.agentclientprotocol.sdk.client.AcpSyncClient;
import com.example.claimsdesk.agent.ClaimsAgentProperties;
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
import jakarta.persistence.EntityManager;
import java.util.function.Supplier;

/**
 * The whole claims desk, in plain Java: every repository and service the screens use, wired together once, here, the
 * same for every application. An application makes one, from what only it can supply, and declares its parts as its
 * own beans; it adds the HTTP endpoints, the event-stream delivery, security, transactions and the database.
 *
 * <ul>
 * <li>{@code entityManager}: the application's JPA {@link EntityManager}, bound to its current transaction
 * <li>{@code tx}: its {@link Transactions}
 * <li>{@code passwords}: BCrypt ({@link PasswordHasher})
 * <li>{@code mail}: its account e-mails ({@link AccountMail})
 * <li>{@code properties}: the agent's settings, {@code claims-desk.agent.*}
 * <li>{@code agent}: the in-process ACP client, made on first use; its session updates go to {@link #chatEvents()} and
 * its permission requests to {@link #permissionDesk()}
 * </ul>
 */
public final class ClaimsDeskCore {

    private final AuthorityRepository authorityRepository;
    private final UserRepository userRepository;
    private final PolicyHolderRepository policyHolderRepository;
    private final PolicyRepository policyRepository;
    private final CoverageRepository coverageRepository;
    private final ClaimRepository claimRepository;
    private final EvidenceRepository evidenceRepository;
    private final ClaimNoteRepository claimNoteRepository;
    private final ConversationRepository conversationRepository;

    private final UserService userService;
    private final AccountService accountService;
    private final UserManagement userManagement;
    private final AuthorityService authorityService;

    private final ClaimAccess claimAccess;
    private final ClaimService claimService;
    private final ClaimDecisionService claimDecisionService;
    private final ClaimParticularsService claimParticularsService;

    private final PolicyHolderService policyHolderService;
    private final PolicyService policyService;
    private final CoverageService coverageService;
    private final EvidenceService evidenceService;
    private final ClaimNoteService claimNoteService;
    private final ConversationService conversationService;

    private final ChatEvents chatEvents;
    private final PersonEvents personEvents;
    private final PermissionDesk permissionDesk;
    private final ChatService chatService;
    private final WaitingList waitingList;

    public ClaimsDeskCore(
        EntityManager entityManager,
        Transactions tx,
        PasswordHasher passwords,
        AccountMail mail,
        ClaimsAgentProperties properties,
        Supplier<AcpSyncClient> agent
    ) {
        authorityRepository = new AuthorityRepository(entityManager);
        userRepository = new UserRepository(entityManager);
        policyHolderRepository = new PolicyHolderRepository(entityManager);
        policyRepository = new PolicyRepository(entityManager);
        coverageRepository = new CoverageRepository(entityManager);
        claimRepository = new ClaimRepository(entityManager);
        evidenceRepository = new EvidenceRepository(entityManager);
        claimNoteRepository = new ClaimNoteRepository(entityManager);
        conversationRepository = new ConversationRepository(entityManager);

        userService = new UserService(tx, userRepository, passwords, authorityRepository);
        accountService = new AccountService(tx, userService, userRepository, mail, passwords);
        userManagement = new UserManagement(tx, userService, userRepository, mail);
        authorityService = new AuthorityService(tx, authorityRepository);

        claimAccess = new ClaimAccess(tx, claimRepository);
        claimService = new ClaimService(tx, claimRepository, claimAccess);
        claimDecisionService = new ClaimDecisionService(
            tx,
            claimAccess,
            claimRepository,
            claimNoteRepository,
            coverageRepository,
            properties
        );
        claimParticularsService = new ClaimParticularsService(
            tx,
            claimAccess,
            claimDecisionService,
            coverageRepository,
            evidenceRepository,
            conversationRepository,
            properties
        );

        policyHolderService = new PolicyHolderService(tx, policyHolderRepository);
        policyService = new PolicyService(tx, policyRepository);
        coverageService = new CoverageService(tx, coverageRepository);
        evidenceService = new EvidenceService(tx, evidenceRepository);
        claimNoteService = new ClaimNoteService(tx, claimNoteRepository);
        conversationService = new ConversationService(tx, conversationRepository);

        chatEvents = new ChatEvents();
        personEvents = new PersonEvents();
        permissionDesk = new PermissionDesk(tx, chatEvents, personEvents, claimDecisionService, claimAccess, claimRepository, properties);
        chatService = new ChatService(
            agent,
            chatEvents,
            permissionDesk,
            claimAccess,
            claimRepository,
            conversationRepository,
            claimNoteRepository,
            userRepository,
            tx,
            properties
        );
        waitingList = new WaitingList(permissionDesk, claimAccess);
    }

    /** Stops the conversations' turns and ends every open event stream; the application calls it as it shuts down. */
    public void stop() {
        personEvents.stop();
        chatService.stop();
    }

    public AuthorityRepository authorityRepository() {
        return authorityRepository;
    }

    public UserRepository userRepository() {
        return userRepository;
    }

    public PolicyHolderRepository policyHolderRepository() {
        return policyHolderRepository;
    }

    public PolicyRepository policyRepository() {
        return policyRepository;
    }

    public CoverageRepository coverageRepository() {
        return coverageRepository;
    }

    public ClaimRepository claimRepository() {
        return claimRepository;
    }

    public EvidenceRepository evidenceRepository() {
        return evidenceRepository;
    }

    public ClaimNoteRepository claimNoteRepository() {
        return claimNoteRepository;
    }

    public ConversationRepository conversationRepository() {
        return conversationRepository;
    }

    public UserService userService() {
        return userService;
    }

    public AccountService accountService() {
        return accountService;
    }

    public UserManagement userManagement() {
        return userManagement;
    }

    public AuthorityService authorityService() {
        return authorityService;
    }

    public ClaimAccess claimAccess() {
        return claimAccess;
    }

    public ClaimService claimService() {
        return claimService;
    }

    public ClaimDecisionService claimDecisionService() {
        return claimDecisionService;
    }

    public ClaimParticularsService claimParticularsService() {
        return claimParticularsService;
    }

    public PolicyHolderService policyHolderService() {
        return policyHolderService;
    }

    public PolicyService policyService() {
        return policyService;
    }

    public CoverageService coverageService() {
        return coverageService;
    }

    public EvidenceService evidenceService() {
        return evidenceService;
    }

    public ClaimNoteService claimNoteService() {
        return claimNoteService;
    }

    public ConversationService conversationService() {
        return conversationService;
    }

    public ChatEvents chatEvents() {
        return chatEvents;
    }

    public PersonEvents personEvents() {
        return personEvents;
    }

    public PermissionDesk permissionDesk() {
        return permissionDesk;
    }

    public ChatService chatService() {
        return chatService;
    }

    public WaitingList waitingList() {
        return waitingList;
    }
}
