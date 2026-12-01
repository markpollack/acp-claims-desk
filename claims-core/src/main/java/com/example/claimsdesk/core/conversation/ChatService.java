package com.example.claimsdesk.core.conversation;

import com.agentclientprotocol.sdk.client.AcpSyncClient;
import com.agentclientprotocol.sdk.client.queue.AcpTurnQueue;
import com.agentclientprotocol.sdk.client.queue.QueuedTurn;
import com.agentclientprotocol.sdk.spec.AcpCaller;
import com.agentclientprotocol.sdk.spec.AcpSchema.CloseSessionRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.ContentBlock;
import com.agentclientprotocol.sdk.spec.AcpSchema.NewSessionRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.PromptRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.PromptResponse;
import com.agentclientprotocol.sdk.spec.AcpSchema.TextContent;
import com.example.claimsdesk.agent.Actor;
import com.example.claimsdesk.agent.ClaimsAgentProperties;
import com.example.claimsdesk.agent.ClaimsMeta;
import com.example.claimsdesk.core.claims.ClaimAccess;
import com.example.claimsdesk.core.claims.ClaimDecisionService;
import com.example.claimsdesk.core.data.ClaimRepository;
import com.example.claimsdesk.core.data.ConversationRepository;
import com.example.claimsdesk.core.data.UserRepository;
import com.example.claimsdesk.core.domain.Claim;
import com.example.claimsdesk.core.domain.Conversation;
import com.example.claimsdesk.core.error.NotFoundException;
import java.math.RoundingMode;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Chat with the agent about a claim: one conversation per claim, shared by everyone who may see the claim (its
 * adjuster, and a supervisor who joins). It talks to the agent through the in-process ACP client.
 *
 * <p>The mention decides: a message goes to the agent if and only if its text mentions {@code @agent}, whether one
 * person or several are in the conversation. Messages for the agent queue, one turn at a time, in the SDK's
 * {@link AcpTurnQueue}, and each prompt carries its own sender as its {@link AcpCaller}, taken from the server's
 * authenticated principal ({@link Actor#toCaller()}). Any other message is for the
 * people only and starts no turn: everyone sees it, and the agent is given it, as context, at the start of its next
 * turn. When a person allows the agent to write the decision draft, the draft joins the claim's timeline: a note, not
 * an approval ({@link PermissionDesk#answer}). Anyone who may see the claim may stop the agent's running turn
 * ({@link #cancel}).
 *
 * <p>The database is read and written only in the calls an application's endpoint makes, inside its transaction; the
 * agent's turns, on their own thread, touch none.
 */
public class ChatService {

    /** The {@code @agent} mention, as a word, in any case. */
    private static final Pattern MENTION = Pattern.compile("(?i)(?<![\\w@])@agent\\b");
    /** A mention that opens the message, with what separates it from the rest, which the agent is not sent. */
    private static final Pattern LEADING_MENTION = Pattern.compile("(?i)^\\s*@agent\\b[\\s,:]*");

    /**
     * An open conversation: its record, its ACP session and directory, what people said to each other since the agent's
     * last turn, and the end of what its turns have shown so far (each turn's message, then its end, in turn order).
     */
    public record OpenConversation(
        Long conversationId,
        Long claimId,
        String sessionId,
        Path workingDirectory,
        List<String> saidToPeople,
        AtomicReference<CompletableFuture<Void>> shown
    ) {}

    private final Supplier<AcpSyncClient> agent;
    private final ChatEvents events;
    private final PermissionDesk permissions;
    private final ClaimAccess claimAccess;
    private final ClaimDecisionService decisions;
    private final ClaimRepository claimRepository;
    private final ConversationRepository conversationRepository;
    private final UserRepository userRepository;
    private final ClaimsAgentProperties properties;
    private final Map<Long, CompletableFuture<OpenConversation>> open = new ConcurrentHashMap<>();
    private volatile @Nullable AcpTurnQueue turns;

    public ChatService(
        Supplier<AcpSyncClient> agent,
        ChatEvents events,
        PermissionDesk permissions,
        ClaimAccess claimAccess,
        ClaimDecisionService decisions,
        ClaimRepository claimRepository,
        ConversationRepository conversationRepository,
        UserRepository userRepository,
        ClaimsAgentProperties properties
    ) {
        this.agent = agent;
        this.events = events;
        this.permissions = permissions;
        this.claimAccess = claimAccess;
        this.decisions = decisions;
        this.claimRepository = claimRepository;
        this.conversationRepository = conversationRepository;
        this.userRepository = userRepository;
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
                conversation = start(claim);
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
        AcpCaller caller = actor.toCaller();
        String forAgent = LEADING_MENTION.matcher(text).replaceFirst("");
        synchronized (conversation.shown()) {
            // The queue starts a turn before it hands back the answer of the one before; the conversation shows each
            // turn's message once the turn starts and the turn before it has been shown ending, as it always did.
            AtomicBoolean began = new AtomicBoolean();
            CompletableFuture<Void> started = new CompletableFuture<>();
            CompletableFuture<PromptResponse> answered = new CompletableFuture<>();
            conversation
                .shown()
                .set(
                    conversation
                        .shown()
                        .get()
                        .thenCompose(shownBefore -> started)
                        .thenRun(() -> events.said(sessionId, actor.login(), text, true))
                        .thenCompose(said -> answered)
                        .handle((response, error) -> {
                            if (error == null) {
                                events.done(sessionId, response.stopReason().value());
                            } else if (began.get()) {
                                events.failed(sessionId, cause(error).getMessage());
                            }
                            return null;
                        })
                );
            QueuedTurn turn;
            try {
                turn = turns()
                    .submit(sessionId, caller, () -> {
                        var request = new PromptRequest(sessionId, prompt(conversation, forAgent.isBlank() ? text : forAgent), caller.addToMeta(null));
                        began.set(true);
                        started.complete(null);
                        return request;
                    });
            } catch (RuntimeException e) {
                started.completeExceptionally(e);
                answered.completeExceptionally(e);
                throw e;
            }
            turn
                .response()
                .whenComplete((response, error) -> {
                    if (error == null) {
                        answered.complete(response);
                    } else {
                        started.completeExceptionally(error);
                        answered.completeExceptionally(error);
                    }
                });
        }
    }

    /**
     * One person's answer to a pending permission request in the claim's conversation ({@link PermissionDesk#answer}).
     *
     * @return what to tell the conversation, the people and the agent: the application runs it once its transaction
     *     has committed, so nobody hears of a decision before it is stored
     */
    public Runnable answer(Long claimId, String requestId, boolean allow, Actor actor) {
        claimAccess.claim(claimId, actor);
        return permissions.answer(claimId, requestId, allow, actor);
    }

    /**
     * Stops the agent's running turn in the claim's conversation, for anyone who may see the claim: the in-process ACP
     * client sends {@code session/cancel} for its session, and the agent passes it on to its CLI. Permission requests
     * still waiting in the turn are shown cancelled and answered "cancelled". The turn ends when the agent answers,
     * with stop reason {@code cancelled}, which the conversation shows as the turn's {@code done}. Turns waiting behind
     * it stay queued and run next.
     *
     * @return whether a running turn was asked to stop: false if none was running, or it was already stopping
     */
    public boolean cancel(Long claimId, Actor actor) {
        String sessionId = current(claimId, actor).sessionId();
        boolean stopping = turns()
            .turns(sessionId)
            .stream()
            .filter(turn -> turn.state() == QueuedTurn.State.RUNNING)
            .findFirst()
            .map(QueuedTurn::cancel)
            .orElse(false);
        permissions.cancelled(sessionId);
        return stopping;
    }

    /** Ends the claim's conversation for everyone, and stops its agent CLI. */
    public void close(Long claimId, Actor actor) {
        claimAccess.claim(claimId, actor);
        CompletableFuture<OpenConversation> started = open.remove(claimId);
        if (started != null) {
            OpenConversation conversation = started.join();
            turns().cancelAll(conversation.sessionId());
            permissions.closed(conversation.sessionId());
            agent.get().closeSession(new CloseSessionRequest(conversation.sessionId()));
            events.end(conversation.sessionId());
        }
    }

    /** Stops every conversation's turns; the application calls it as it shuts down. */
    public void stop() {
        AcpTurnQueue queue = turns;
        if (queue != null) {
            queue.close();
        }
    }

    /** The turn queue over the in-process ACP client, made when the first turn is sent. */
    private AcpTurnQueue turns() {
        AcpTurnQueue queue = turns;
        if (queue == null) {
            synchronized (this) {
                queue = turns;
                if (queue == null) {
                    queue = AcpTurnQueue.create(agent.get());
                    turns = queue;
                }
            }
        }
        return queue;
    }

    private static Throwable cause(Throwable error) {
        return error instanceof CompletionException && error.getCause() != null ? error.getCause() : error;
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

    private OpenConversation start(Claim claim) {
        Path workingDirectory = properties
            .workRoot()
            .resolve(claim.getClaimNumber() + "-" + UUID.randomUUID())
            .toAbsolutePath()
            .normalize();
        String payableMaximum = decisions.payableMaximum(claim).setScale(0, RoundingMode.DOWN).toPlainString();
        var request = new NewSessionRequest(
            workingDirectory.toString(),
            List.of(),
            null,
            ClaimsMeta.forSession(claim.getClaimNumber(), claim.getPolicy().getPolicyNumber(), payableMaximum)
        );
        String sessionId = agent.get().newSession(request).sessionId();
        Conversation conversation = conversationRepository.add(
            new Conversation()
                .claim(claimRepository.getReference(claim.getId()))
                .workingDirectory(workingDirectory.toString())
                .createdAt(Instant.now())
                .acpSessionId(sessionId)
        );
        OpenConversation started = new OpenConversation(
            conversation.getId(),
            claim.getId(),
            sessionId,
            workingDirectory,
            new ArrayList<>(),
            new AtomicReference<>(CompletableFuture.completedFuture(null))
        );
        String adjuster = claim.getAssignedAdjuster() == null ? null : claim.getAssignedAdjuster().getLogin();
        permissions.opened(sessionId, claim.getId(), claim.getClaimNumber(), adjuster, workingDirectory);
        return started;
    }

    private void addParticipant(Long conversationId, Actor actor) {
        conversationRepository
            .findOneWithParticipants(conversationId)
            .ifPresent(conversation -> userRepository.findOneByLogin(actor.login()).ifPresent(conversation::addParticipant));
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
