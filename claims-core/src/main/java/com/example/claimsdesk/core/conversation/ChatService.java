package com.example.claimsdesk.core.conversation;

import com.agentclientprotocol.sdk.client.AcpSyncClient;
import com.agentclientprotocol.sdk.spec.AcpSchema.CloseSessionRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.ContentBlock;
import com.agentclientprotocol.sdk.spec.AcpSchema.NewSessionRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.PromptRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.TextContent;
import com.example.claimsdesk.agent.Actor;
import com.example.claimsdesk.agent.ClaimsAgentProperties;
import com.example.claimsdesk.agent.ClaimsMeta;
import com.example.claimsdesk.agent.WorkingDirectory;
import com.example.claimsdesk.core.Transactions;
import com.example.claimsdesk.core.claims.ClaimAccess;
import com.example.claimsdesk.core.data.ClaimNoteRepository;
import com.example.claimsdesk.core.data.ClaimRepository;
import com.example.claimsdesk.core.data.ConversationRepository;
import com.example.claimsdesk.core.data.UserRepository;
import com.example.claimsdesk.core.domain.Claim;
import com.example.claimsdesk.core.domain.ClaimNote;
import com.example.claimsdesk.core.domain.Conversation;
import com.example.claimsdesk.core.domain.enumeration.NoteKind;
import com.example.claimsdesk.core.error.NotFoundException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Chat with the agent about a claim: one conversation per claim, shared by everyone who may see the claim (its
 * adjuster, and a supervisor who joins). It talks to the agent through the in-process ACP client.
 *
 * <p>The mention decides: a message goes to the agent if and only if its text mentions {@code @agent}, whether one
 * person or several are in the conversation. Messages for the agent queue, one turn at a time, and each prompt carries
 * its own sender in {@code _meta}, taken from the server's authenticated principal. Any other message is for the
 * people only and starts no turn: everyone sees it, and the agent is given it, as context, at the start of its next
 * turn. When a person has allowed the decision draft, the
 * draft joins the claim's timeline before the agent asks for its approval, or at the end of the turn: a note, not an
 * approval.
 */
public class ChatService {

    private static final Logger LOG = LoggerFactory.getLogger(ChatService.class);

    /** The {@code @agent} mention, as a word, in any case. */
    private static final Pattern MENTION = Pattern.compile("(?i)(?<![\\w@])@agent\\b");
    /** A mention that opens the message, with what separates it from the rest, which the agent is not sent. */
    private static final Pattern LEADING_MENTION = Pattern.compile("(?i)^\\s*@agent\\b[\\s,:]*");

    /**
     * An open conversation: its record, its ACP session and directory, its queue of turns, and what people said to each
     * other since the agent's last turn.
     */
    public record OpenConversation(
        Long conversationId,
        Long claimId,
        String sessionId,
        Path workingDirectory,
        ExecutorService turns,
        List<String> saidToPeople
    ) {}

    private final Supplier<AcpSyncClient> agent;
    private final ChatEvents events;
    private final PermissionDesk permissions;
    private final ClaimAccess claimAccess;
    private final ClaimRepository claimRepository;
    private final ConversationRepository conversationRepository;
    private final ClaimNoteRepository claimNoteRepository;
    private final UserRepository userRepository;
    private final Transactions tx;
    private final ClaimsAgentProperties properties;
    private final Map<Long, CompletableFuture<OpenConversation>> open = new ConcurrentHashMap<>();

    public ChatService(
        Supplier<AcpSyncClient> agent,
        ChatEvents events,
        PermissionDesk permissions,
        ClaimAccess claimAccess,
        ClaimRepository claimRepository,
        ConversationRepository conversationRepository,
        ClaimNoteRepository claimNoteRepository,
        UserRepository userRepository,
        Transactions tx,
        ClaimsAgentProperties properties
    ) {
        this.agent = agent;
        this.events = events;
        this.permissions = permissions;
        this.claimAccess = claimAccess;
        this.claimRepository = claimRepository;
        this.conversationRepository = conversationRepository;
        this.claimNoteRepository = claimNoteRepository;
        this.userRepository = userRepository;
        this.tx = tx;
        this.properties = properties;
    }

    /** Opens the claim's conversation, or joins it if it is open, and records the actor as a participant. */
    public OpenConversation open(Long claimId, Actor actor) {
        Claim claim = claimAccess.claim(claimId, actor);
        CompletableFuture<OpenConversation> started = new CompletableFuture<>();
        CompletableFuture<OpenConversation> existing = open.putIfAbsent(claimId, started);
        OpenConversation conversation;
        if (existing != null) {
            conversation = existing.join();
        } else {
            try {
                conversation = start(claim, actor);
                started.complete(conversation);
            } catch (RuntimeException e) {
                open.remove(claimId);
                started.completeExceptionally(e);
                throw e;
            }
        }
        addParticipant(conversation.conversationId(), actor);
        return conversation;
    }

    /**
     * Opens the actor's stream of the claim's conversation ({@link ChatEvents}).
     *
     * @return what the application calls when the stream ends
     */
    public Runnable stream(Long claimId, Actor actor, EventStream stream) {
        return events.subscribe(current(claimId, actor).sessionId(), actor, stream);
    }

    /** Whether a message is for the agent: its text mentions {@code @agent}. */
    public static boolean toAgent(String text) {
        return MENTION.matcher(text).find();
    }

    /**
     * A message from the actor. If it mentions {@code @agent}, it queues a turn, and the answer arrives on the
     * conversation's stream. Otherwise it is for the people only: shown at once and kept for the agent's next turn.
     */
    public void send(Long claimId, Actor actor, String text) {
        boolean toAgent = toAgent(text);
        OpenConversation conversation = current(claimId, actor);
        String sessionId = conversation.sessionId();
        if (!toAgent) {
            synchronized (conversation.saidToPeople()) {
                conversation.saidToPeople().add(actor.login() + " (to people): " + text);
                events.said(sessionId, actor.login(), text, false);
            }
            return;
        }
        conversation.turns().execute(() -> {
            events.said(sessionId, actor.login(), text, true);
            String forAgent = LEADING_MENTION.matcher(text).replaceFirst("");
            var request = new PromptRequest(sessionId, prompt(conversation, forAgent.isBlank() ? text : forAgent), ClaimsMeta.from(actor));
            try {
                events.done(sessionId, agent.get().prompt(request).stopReason().value());
            } catch (RuntimeException e) {
                events.failed(sessionId, e.getMessage());
            }
            recordAllowedDraft(conversation);
        });
    }

    /** One person's answer to a pending permission request in the claim's conversation. */
    public void answer(Long claimId, String requestId, boolean allow, Actor actor) {
        claimAccess.claim(claimId, actor);
        permissions.answer(claimId, requestId, allow, actor);
    }

    /** Ends the claim's conversation for everyone, and stops its agent CLI. */
    public void close(Long claimId, Actor actor) {
        claimAccess.claim(claimId, actor);
        CompletableFuture<OpenConversation> started = open.remove(claimId);
        if (started != null) {
            OpenConversation conversation = started.join();
            conversation.turns().shutdownNow();
            permissions.closed(conversation.sessionId());
            agent.get().closeSession(new CloseSessionRequest(conversation.sessionId()));
            events.end(conversation.sessionId());
        }
    }

    /** Stops every conversation's turns; the application calls it as it shuts down. */
    public void stop() {
        open.values().forEach(started -> started.thenAccept(conversation -> conversation.turns().shutdownNow()));
    }

    /** The message, after what the people said to each other since the agent's last turn, if anything. */
    private static List<ContentBlock> prompt(OpenConversation conversation, String text) {
        List<String> said;
        synchronized (conversation.saidToPeople()) {
            said = List.copyOf(conversation.saidToPeople());
            conversation.saidToPeople().clear();
        }
        if (said.isEmpty()) {
            return List.of(new TextContent(text));
        }
        return List.of(new TextContent("Since your last turn:\n" + String.join("\n", said)), new TextContent(text));
    }

    private OpenConversation start(Claim claim, Actor actor) {
        Path workingDirectory = properties
            .workRoot()
            .resolve(claim.getClaimNumber() + "-" + UUID.randomUUID())
            .toAbsolutePath()
            .normalize();
        var request = new NewSessionRequest(
            workingDirectory.toString(),
            List.of(),
            null,
            ClaimsMeta.forSession(claim.getClaimNumber(), claim.getPolicy().getPolicyNumber(), actor)
        );
        String sessionId = agent.get().newSession(request).sessionId();
        Conversation conversation = tx.write(() ->
            conversationRepository.save(
                new Conversation()
                    .claim(claimRepository.getReferenceById(claim.getId()))
                    .workingDirectory(workingDirectory.toString())
                    .createdAt(Instant.now())
                    .acpSessionId(sessionId)
            )
        );
        OpenConversation started = new OpenConversation(
            conversation.getId(),
            claim.getId(),
            sessionId,
            workingDirectory,
            Executors.newSingleThreadExecutor(),
            new ArrayList<>()
        );
        permissions.opened(sessionId, claim.getId(), claim.getClaimNumber(), workingDirectory, () -> recordAllowedDraft(started));
        return started;
    }

    private void addParticipant(Long conversationId, Actor actor) {
        tx.run(() ->
            conversationRepository
                .findOneWithEagerRelationships(conversationId)
                .ifPresent(conversation ->
                    userRepository
                        .findOneByLogin(actor.login())
                        .ifPresent(user -> conversationRepository.save(conversation.addParticipant(user)))
                )
        );
    }

    /**
     * Adds the draft a person allowed to the claim's timeline, if the file holds what they allowed. Called before the
     * agent's approval request is shown and at the end of each turn; the draft is recorded once.
     */
    private void recordAllowedDraft(OpenConversation conversation) {
        permissions.takeAllowedDraft(conversation.sessionId()).ifPresent(draft -> {
            Path file = conversation.workingDirectory().resolve(WorkingDirectory.DRAFT);
            if (!draft.content().equals(read(file))) {
                LOG.warn("The draft in {} is not the one {} allowed; not recorded", file, draft.allowedBy());
                return;
            }
            ClaimNote note = tx.write(() ->
                claimNoteRepository.save(
                    new ClaimNote()
                        .claim(claimRepository.getReferenceById(conversation.claimId()))
                        .kind(NoteKind.AGENT_SUMMARY)
                        .author("agent, write allowed by " + draft.allowedBy())
                        .body(draft.content())
                        .createdAt(Instant.now())
                )
            );
            events.note(conversation.sessionId(), new ChatEvents.Note(note.getId(), note.getKind().name(), note.getAuthor()));
        });
    }

    private static String read(Path file) {
        try {
            return Files.isRegularFile(file) ? Files.readString(file) : "";
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private OpenConversation current(Long claimId, Actor actor) {
        claimAccess.claim(claimId, actor);
        CompletableFuture<OpenConversation> conversation = open.get(claimId);
        if (conversation == null) {
            throw new NoConversationException();
        }
        return conversation.join();
    }

    public static class NoConversationException extends NotFoundException {

        NoConversationException() {
            super("No such conversation");
        }
    }
}
