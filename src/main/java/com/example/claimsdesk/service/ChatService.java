package com.example.claimsdesk.service;

import com.agentclientprotocol.sdk.client.AcpSyncClient;
import com.agentclientprotocol.sdk.spec.AcpSchema.CloseSessionRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.NewSessionRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.PromptRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.TextContent;
import com.example.claimsdesk.agent.ClaimsAgentProperties;
import com.example.claimsdesk.agent.ClaimsMeta;
import com.example.claimsdesk.agent.ClaimsMeta.Actor;
import com.example.claimsdesk.domain.Claim;
import com.example.claimsdesk.domain.Conversation;
import com.example.claimsdesk.repository.ClaimRepository;
import com.example.claimsdesk.repository.ConversationRepository;
import com.example.claimsdesk.repository.UserRepository;
import com.example.claimsdesk.security.AuthoritiesConstants;
import jakarta.annotation.PreDestroy;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/**
 * Chat with the agent about a claim: one conversation per person and claim, for now (step 4 shares them). It talks to
 * the agent through the in-process ACP client, and puts the person acting, taken from the server's authenticated
 * principal, in {@code _meta} on {@code session/new} and on every {@code session/prompt}.
 */
@Service
public class ChatService {

    /** An open conversation: its record, its ACP session, and whether a turn is running. */
    public record OpenConversation(Long conversationId, String sessionId, AtomicBoolean busy) {}

    public static class ConversationBusyException extends RuntimeException {

        ConversationBusyException() {
            super("The agent is still answering");
        }
    }

    private final AcpSyncClient agent;
    private final ChatEvents events;
    private final ClaimRepository claimRepository;
    private final ConversationRepository conversationRepository;
    private final UserRepository userRepository;
    private final ClaimsAgentProperties properties;
    private final Map<String, CompletableFuture<OpenConversation>> open = new ConcurrentHashMap<>();
    private final ExecutorService turns = Executors.newVirtualThreadPerTaskExecutor();

    public ChatService(
        AcpSyncClient agent,
        ChatEvents events,
        ClaimRepository claimRepository,
        ConversationRepository conversationRepository,
        UserRepository userRepository,
        ClaimsAgentProperties properties
    ) {
        this.agent = agent;
        this.events = events;
        this.claimRepository = claimRepository;
        this.conversationRepository = conversationRepository;
        this.userRepository = userRepository;
        this.properties = properties;
    }

    /** Opens the actor's conversation about the claim, starting the agent for it if it is not open yet. */
    public OpenConversation open(Long claimId, Actor actor) {
        Claim claim = visibleClaim(claimId, actor);
        CompletableFuture<OpenConversation> started = new CompletableFuture<>();
        CompletableFuture<OpenConversation> existing = open.putIfAbsent(key(claimId, actor), started);
        if (existing != null) {
            return existing.join();
        }
        try {
            started.complete(start(claim, actor));
        } catch (RuntimeException e) {
            open.remove(key(claimId, actor));
            started.completeExceptionally(e);
            throw e;
        }
        return started.join();
    }

    public SseEmitter stream(Long claimId, Actor actor) {
        return events.subscribe(current(claimId, actor).sessionId());
    }

    /** Sends a message to the agent; its answer arrives on the conversation's stream. */
    public void send(Long claimId, Actor actor, String text) {
        OpenConversation conversation = current(claimId, actor);
        if (!conversation.busy().compareAndSet(false, true)) {
            throw new ConversationBusyException();
        }
        String sessionId = conversation.sessionId();
        events.said(sessionId, actor.login(), text);
        var request = new PromptRequest(sessionId, List.of(new TextContent(text)), ClaimsMeta.forPrompt(actor));
        turns.execute(() -> {
            try {
                events.done(sessionId, agent.prompt(request).stopReason().value());
            } catch (RuntimeException e) {
                events.failed(sessionId, e.getMessage());
            } finally {
                conversation.busy().set(false);
            }
        });
    }

    /** Ends the actor's conversation about the claim, and stops its agent CLI. */
    public void close(Long claimId, Actor actor) {
        visibleClaim(claimId, actor);
        Optional.ofNullable(open.remove(key(claimId, actor)))
            .map(CompletableFuture::join)
            .ifPresent(conversation -> {
                agent.closeSession(new CloseSessionRequest(conversation.sessionId()));
                events.end(conversation.sessionId());
            });
    }

    @PreDestroy
    void stop() {
        turns.shutdownNow();
    }

    private OpenConversation start(Claim claim, Actor actor) {
        Path workingDirectory = properties.workRoot().resolve(claim.getClaimNumber() + "-" + UUID.randomUUID());
        Conversation conversation = new Conversation()
            .claim(claim)
            .workingDirectory(workingDirectory.toAbsolutePath().toString())
            .createdAt(Instant.now());
        userRepository.findOneByLogin(actor.login()).ifPresent(conversation::addParticipant);
        var request = new NewSessionRequest(
            conversation.getWorkingDirectory(),
            List.of(),
            null,
            ClaimsMeta.forSession(claim.getClaimNumber(), actor)
        );
        String sessionId = agent.newSession(request).sessionId();
        conversation = conversationRepository.save(conversation.acpSessionId(sessionId));
        return new OpenConversation(conversation.getId(), sessionId, new AtomicBoolean());
    }

    private OpenConversation current(Long claimId, Actor actor) {
        visibleClaim(claimId, actor);
        CompletableFuture<OpenConversation> conversation = open.get(key(claimId, actor));
        if (conversation == null) {
            throw new NoConversationException();
        }
        return conversation.join();
    }

    /** The claim, if the actor may see it: its assigned adjuster, or a supervisor. Step 4 applies this everywhere. */
    private Claim visibleClaim(Long claimId, Actor actor) {
        Claim claim = claimRepository.findOneWithToOneRelationships(claimId).orElseThrow(NoConversationException::new);
        boolean supervisor = actor.authorities().contains(AuthoritiesConstants.SUPERVISOR);
        boolean assigned = claim.getAssignedAdjuster() != null && actor.login().equals(claim.getAssignedAdjuster().getLogin());
        if (!supervisor && !(assigned && actor.authorities().contains(AuthoritiesConstants.ADJUSTER))) {
            throw new AccessDeniedException("Not your claim");
        }
        return claim;
    }

    private static String key(Long claimId, Actor actor) {
        return claimId + ":" + actor.login();
    }

    public static class NoConversationException extends RuntimeException {

        NoConversationException() {
            super("No such conversation");
        }
    }
}
