package com.example.claimsdesk.core.conversation;

import static org.assertj.core.api.Assertions.assertThat;

import com.agentclientprotocol.sdk.agent.AcpAgent;
import com.agentclientprotocol.sdk.agent.AcpSyncAgent;
import com.agentclientprotocol.sdk.agent.SyncPromptContext;
import com.agentclientprotocol.sdk.agent.transport.InMemoryTransportPair;
import com.agentclientprotocol.sdk.client.AcpClient;
import com.agentclientprotocol.sdk.client.AcpSyncClient;
import com.agentclientprotocol.sdk.spec.AcpCaller;
import com.agentclientprotocol.sdk.spec.AcpSchema.CloseSessionResponse;
import com.agentclientprotocol.sdk.spec.AcpSchema.NewSessionResponse;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionOption;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionOptionKind;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionSelected;
import com.agentclientprotocol.sdk.spec.AcpSchema.PromptRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.PromptResponse;
import com.agentclientprotocol.sdk.spec.AcpSchema.RequestPermissionRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.TextContent;
import com.agentclientprotocol.sdk.spec.AcpSchema.ToolCallStatus;
import com.agentclientprotocol.sdk.spec.AcpSchema.ToolCallUpdate;
import com.agentclientprotocol.sdk.spec.AcpSchema.ToolKind;
import com.example.claimsdesk.agent.Actor;
import com.example.claimsdesk.agent.ClaimsAgentProperties;
import com.example.claimsdesk.agent.WorkingDirectory;
import com.example.claimsdesk.core.claims.ClaimAccess;
import com.example.claimsdesk.core.claims.ClaimDecisionService;
import com.example.claimsdesk.core.data.ClaimNoteRepository;
import com.example.claimsdesk.core.data.ClaimRepository;
import com.example.claimsdesk.core.data.ConversationRepository;
import com.example.claimsdesk.core.data.CoverageRepository;
import com.example.claimsdesk.core.data.UserRepository;
import com.example.claimsdesk.core.domain.Claim;
import com.example.claimsdesk.core.domain.Conversation;
import com.example.claimsdesk.core.domain.Policy;
import com.example.claimsdesk.core.domain.User;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Stopping the agent's running turn ({@link ChatService#cancel}), over the in-process ACP client and a small agent that
 * works until it is cancelled. No database: the claim and the conversation's record are kept in memory.
 */
class ChatServiceCancelTest {

    private static final Long CLAIM = 5L;

    @TempDir
    Path workRoot;

    private final List<String> events = new CopyOnWriteArrayList<>();
    private final List<String> cancelsSeen = new CopyOnWriteArrayList<>();
    private AcpSyncAgent agent;
    private AcpSyncClient client;
    private PermissionDesk permissions;
    private ChatService chat;

    @BeforeEach
    void start() {
        var properties = new ClaimsAgentProperties(List.of("none"), null, null, workRoot, workRoot, null, null, null);
        Claim claim = new Claim()
            .id(CLAIM)
            .claimNumber("CLM-2026-0005")
            .policy(new Policy().id(1L).policyNumber("HG-402117"))
            .assignedAdjuster(user("bob"));
        var claims = new ClaimRepository(null) {
            @Override
            public Optional<Claim> findOneWithEagerRelationships(Long id) {
                return Optional.of(claim).filter(c -> c.getId().equals(id));
            }

            @Override
            public Claim getReference(Long id) {
                return claim;
            }
        };
        var claimAccess = new ClaimAccess(claims);
        var decisions = new ClaimDecisionService(claimAccess, new ClaimNoteRepository(null), new CoverageRepository(null), properties) {
            @Override
            public BigDecimal payableMaximum(Claim c) {
                return new BigDecimal("37500");
            }
        };
        var conversations = new ConversationRepository(null) {
            @Override
            public Conversation add(Conversation conversation) {
                return conversation.id(1L);
            }

            @Override
            public Optional<Conversation> findOneWithParticipants(Long id) {
                return Optional.empty();
            }
        };
        var users = new UserRepository(null) {
            @Override
            public Optional<User> findOneByLogin(String login) {
                return Optional.empty();
            }
        };
        var chatEvents = new ChatEvents();
        permissions = new PermissionDesk(chatEvents, new PersonEvents(), decisions, claims, new ClaimNoteRepository(null), properties);

        var pair = InMemoryTransportPair.create();
        // Each session's id is its working directory, so the agent knows where the decision draft goes.
        agent = AcpAgent.sync(pair.agentTransport())
            .newSessionHandler(request -> new NewSessionResponse(request.cwd()))
            .promptHandler(this::turn)
            .closeSessionHandler(request -> new CloseSessionResponse())
            .build();
        agent.start();
        client = AcpClient.sync(pair.clientTransport())
            .sessionUpdateHandler(chatEvents::update)
            .requestPermissionHandler(permissions::ask)
            .build();
        client.initialize();
        chat = new ChatService(() -> client, chatEvents, permissions, claimAccess, decisions, claims, conversations, users, properties);
        chat.open(CLAIM, bob());
        chat.stream(CLAIM, bob(), new Recorder());
    }

    @AfterEach
    void stop() {
        chat.stop();
        client.close();
        agent.close();
    }

    @Test
    void stoppingTheRunningTurnEndsItCancelledAndTheConversationShowsIt() throws Exception {
        chat.send(CLAIM, bob(), "@agent Work through it slowly");
        await(() -> text().contains("Working."));

        assertThat(chat.cancel(CLAIM, alice())).as("anyone who may see the claim may stop it").isTrue();

        await(() -> events.contains("done cancelled"));
        assertThat(cancelsSeen).as("the agent heard session/cancel").hasSize(1);
        assertThat(chat.cancel(CLAIM, bob())).as("nothing is running any more").isFalse();
    }

    @Test
    void theSessionCheckAdmitsWhoMaySeeTheClaimWhoeverOpenedTheConversationAndNobodyOnceItIsClosed() {
        String sessionId = chat.open(CLAIM, bob()).sessionId();

        assertThat(permissions.maySee(sessionId, bob())).as("the claim's adjuster").isTrue();
        assertThat(permissions.maySee(sessionId, alice())).as("a supervisor, who did not open it").isTrue();
        assertThat(permissions.maySee(sessionId, Actor.of("doug", List.of("ROLE_ADJUSTER")))).as("another adjuster").isFalse();
        assertThat(permissions.maySee(sessionId, Actor.of("user", List.of("ROLE_USER")))).isFalse();
        assertThat(permissions.maySee("no-such-session", bob())).isFalse();

        chat.close(CLAIM, bob());

        assertThat(permissions.maySee(sessionId, bob())).isFalse();
    }

    @Test
    void aTurnWaitingBehindTheStoppedOneStaysQueuedAndRunsNext() throws Exception {
        chat.send(CLAIM, bob(), "@agent Work through it slowly");
        await(() -> text().contains("Working."));
        chat.send(CLAIM, alice(), "@agent And the deductible?");

        chat.cancel(CLAIM, bob());

        await(() -> events.contains("done end_turn"));
        assertThat(events).containsSubsequence(
            "said bob @agent Work through it slowly",
            "done cancelled",
            "said alice @agent And the deductible?",
            "done end_turn"
        );
        assertThat(text()).endsWith("Answered alice.");
        assertThat(cancelsSeen).hasSize(1);
    }

    @Test
    void aPermissionRequestStillWaitingEndsCancelledAndNobodyCanAnswerItAfter() throws Exception {
        chat.send(CLAIM, bob(), "@agent Draft the decision: write it");
        await(() -> events.contains("permission pending"));
        String requestId = permissions.needsYou(bob()).getFirst().requestId();

        chat.cancel(CLAIM, bob());

        await(() -> events.contains("done cancelled"));
        assertThat(events).containsSubsequence("permission pending", "permission cancelled", "done cancelled");
        assertThat(events.stream().filter(e -> e.startsWith("permission ")).toList()).hasSize(2);
        assertThat(text()).contains("Write answered cancelled.");
        assertThat(permissions.needsYou(bob())).isEmpty();
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> chat.answer(CLAIM, requestId, true, bob())).isInstanceOf(
            PermissionDesk.StaleAnswerException.class
        );
    }

    /** The agent: "slowly" works until cancelled; "write" asks to write the decision draft; anything else answers. */
    private PromptResponse turn(PromptRequest request, SyncPromptContext context) {
        String text = request.prompt().stream().map(c -> ((TextContent) c).text()).collect(Collectors.joining("\n"));
        context.onCancel(() -> cancelsSeen.add(context.getSessionId()));
        if (text.contains("slowly")) {
            long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
            while (!context.isCancelled() && System.nanoTime() < deadline) {
                context.sendMessage("Working. ");
                sleep(50);
            }
        } else if (text.contains("write")) {
            var answer = context.client().requestPermission(writeDraft(context.getSessionId()));
            context.sendMessage("Write answered " + (answer.outcome() instanceof PermissionSelected ? "selected" : "cancelled") + ". ");
        } else {
            context.sendMessage("Answered " + AcpCaller.fromMeta(request.meta()).map(AcpCaller::id).orElse("nobody") + ".");
        }
        return context.isCancelled() ? PromptResponse.cancelled() : PromptResponse.endTurn();
    }

    /** Claude Code's Write of the decision draft in the conversation's directory, the request the desk asks people. */
    private static RequestPermissionRequest writeDraft(String sessionId) {
        String file = Path.of(sessionId).resolve(WorkingDirectory.DRAFT).toString();
        var toolCall = new ToolCallUpdate(
            "write-1",
            "Write " + file,
            "Write",
            ToolKind.EDIT,
            ToolCallStatus.PENDING,
            null,
            null,
            Map.of("file_path", file, "content", "Draft."),
            null,
            null
        );
        List<PermissionOption> options = List.of(
            new PermissionOption("once", "Yes", PermissionOptionKind.ALLOW_ONCE),
            new PermissionOption("reject", "No", PermissionOptionKind.REJECT_ONCE)
        );
        return new RequestPermissionRequest(sessionId, toolCall, options);
    }

    /** The stream's events, in short: the event's name and what matters of it. */
    private final class Recorder implements EventStream {

        @Override
        public void send(String name, Object data) {
            Object event = ((ChatEvents.Stamped) data).data();
            events.add(
                switch (event) {
                    case ChatEvents.Said said -> "said " + said.login() + " " + said.text();
                    case ChatEvents.Message message -> "message " + message.text();
                    case ChatEvents.Permission permission -> "permission " + permission.status();
                    case ChatEvents.Done done -> "done " + done.stopReason();
                    default -> name;
                }
            );
        }

        @Override
        public void close() {}

        @Override
        public void fail(Throwable error) {}
    }

    private String text() {
        return events
            .stream()
            .filter(e -> e.startsWith("message "))
            .map(e -> e.substring("message ".length()))
            .collect(Collectors.joining());
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as("within 10 seconds").isLessThan(deadline);
            Thread.sleep(20);
        }
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static User user(String login) {
        User user = new User();
        user.setLogin(login);
        return user;
    }

    private static Actor bob() {
        return new Actor("bob", List.of("ROLE_ADJUSTER"));
    }

    private static Actor alice() {
        return new Actor("alice", List.of("ROLE_SUPERVISOR"));
    }
}
