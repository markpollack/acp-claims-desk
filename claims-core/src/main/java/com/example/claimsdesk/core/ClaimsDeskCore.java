package com.example.claimsdesk.core;

import com.agentclientprotocol.sdk.client.AcpSyncClient;
import com.agentclientprotocol.sdk.identity.AcpSessionAccess;
import com.example.claimsdesk.agent.Actor;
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
import com.example.claimsdesk.core.data.ClaimNoteRepository;
import com.example.claimsdesk.core.data.ClaimRepository;
import com.example.claimsdesk.core.data.ConversationRepository;
import com.example.claimsdesk.core.data.CoverageRepository;
import com.example.claimsdesk.core.data.EvidenceRepository;
import com.example.claimsdesk.core.data.UserRepository;
import com.example.claimsdesk.core.users.PasswordHasher;
import com.example.claimsdesk.core.users.UserService;
import jakarta.persistence.EntityManager;
import java.util.function.Supplier;

/**
 * The whole claims desk, in plain Java: every repository and service the screens use, wired together once, here, the
 * same for every application. An application makes one, from what only it can supply, and calls its parts from its
 * endpoints; it adds the HTTP endpoints, the event-stream delivery, security, transactions and the database.
 *
 * <ul>
 * <li>{@code entityManager}: the application's JPA {@link EntityManager}, bound to its current transaction
 * <li>{@code passwords}: BCrypt ({@link PasswordHasher})
 * <li>{@code properties}: the agent's settings, {@code claims-desk.agent.*}
 * <li>{@code agent}: the in-process ACP client, which the SDK's framework integration builds and initializes; its
 * session updates go to {@link #chatEvents()} and its permission requests to {@link #permissionDesk()}
 * ({@link com.example.claimsdesk.core.conversation.AgentHandlers})
 * </ul>
 *
 * <p>Transactions are the application's: it declares them with its framework's own {@code @Transactional} on the
 * endpoints that call in here. The core reads and writes the database only in those calls; the agent's turns and its
 * permission requests, on their own threads, touch none.
 */
public final class ClaimsDeskCore {

    private final UserService userService;
    private final ClaimService claimService;
    private final ClaimDecisionService claimDecisionService;
    private final ClaimParticularsService claimParticularsService;

    private final ChatEvents chatEvents;
    private final PersonEvents personEvents;
    private final PermissionDesk permissionDesk;
    private final ChatService chatService;
    private final WaitingList waitingList;

    public ClaimsDeskCore(
        EntityManager entityManager,
        PasswordHasher passwords,
        ClaimsAgentProperties properties,
        Supplier<AcpSyncClient> agent
    ) {
        UserRepository userRepository = new UserRepository(entityManager);
        CoverageRepository coverageRepository = new CoverageRepository(entityManager);
        EvidenceRepository evidenceRepository = new EvidenceRepository(entityManager);
        ClaimRepository claimRepository = new ClaimRepository(entityManager);
        ClaimNoteRepository claimNoteRepository = new ClaimNoteRepository(entityManager);
        ConversationRepository conversationRepository = new ConversationRepository(entityManager);

        userService = new UserService(userRepository, passwords);
        ClaimAccess claimAccess = new ClaimAccess(claimRepository);
        claimService = new ClaimService(claimRepository, claimAccess);
        claimDecisionService = new ClaimDecisionService(claimAccess, claimNoteRepository, coverageRepository, properties);
        claimParticularsService = new ClaimParticularsService(
            claimAccess,
            claimDecisionService,
            coverageRepository,
            evidenceRepository,
            conversationRepository,
            properties
        );

        chatEvents = new ChatEvents();
        personEvents = new PersonEvents();
        permissionDesk = new PermissionDesk(chatEvents, personEvents, claimDecisionService, claimRepository, claimNoteRepository, properties);
        chatService = new ChatService(
            agent,
            chatEvents,
            permissionDesk,
            claimAccess,
            claimDecisionService,
            claimRepository,
            conversationRepository,
            userRepository,
            properties
        );
        waitingList = new WaitingList(permissionDesk);
    }

    /**
     * Who may act on an agent session, for the SDK's session check: a signed-in person who may see the conversation's
     * claim ({@link ClaimAccess}), whoever opened it. One conversation, one ACP session, is shared by everyone who may
     * see its claim, so the SDK's default, the session's creator only, would refuse alice's turn in the conversation bob
     * opened. The check reads only what the desk keeps in memory about its open conversations, never the database.
     */
    public AcpSessionAccess sessionAccess() {
        return (sessionId, method, owner, identity) ->
            identity != null && permissionDesk.maySee(sessionId, Actor.of(identity.subject(), identity.authorities()));
    }

    /** Stops the conversations' turns and ends every open event stream; the application calls it as it shuts down. */
    public void stop() {
        personEvents.stop();
        chatService.stop();
    }

    public UserService userService() {
        return userService;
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
