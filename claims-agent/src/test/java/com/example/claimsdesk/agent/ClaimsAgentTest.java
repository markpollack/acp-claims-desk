package com.example.claimsdesk.agent;

import static org.assertj.core.api.Assertions.assertThat;

import com.agentclientprotocol.sdk.agent.support.AcpAgentSupport;
import com.agentclientprotocol.sdk.agent.transport.InMemoryTransportPair;
import com.agentclientprotocol.sdk.client.AcpClient;
import com.agentclientprotocol.sdk.client.AcpSyncClient;
import com.agentclientprotocol.sdk.client.CancellationSignal;
import com.agentclientprotocol.sdk.identity.AcpIdentity;
import com.agentclientprotocol.sdk.identity.AcpIdentityContext;
import com.agentclientprotocol.sdk.spec.AcpCaller;
import com.agentclientprotocol.sdk.spec.AcpSchema.AgentMessageChunk;
import com.agentclientprotocol.sdk.spec.AcpSchema.CloseSessionRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.NewSessionRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionCancelled;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionOption;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionOptionKind;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionSelected;
import com.agentclientprotocol.sdk.spec.AcpSchema.PromptRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.PromptResponse;
import com.agentclientprotocol.sdk.spec.AcpSchema.RequestPermissionRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.RequestPermissionResponse;
import com.agentclientprotocol.sdk.spec.AcpSchema.StopReason;
import com.agentclientprotocol.sdk.spec.AcpSchema.TextContent;
import com.example.claimsdesk.agent.Actor;
import io.github.markpollack.agents.client.acp.AcpRouteSettings;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The agent class over the in-process pair, driving the fake agent CLI over stdio in place of Claude Code. */
class ClaimsAgentTest {

    static final List<String> FAKE_CLI = List.of(
        Path.of(System.getProperty("java.home"), "bin", "java").toString(),
        "-Dlogback.configurationFile=fake-agent-logback.xml",
        FakeAgentCli.MARKER,
        "-cp",
        System.getProperty("java.class.path"),
        FakeAgentCli.class.getName()
    );

    /** Claude Code's official adapter route, whose command the fake CLI replaces, as each app's test configuration has it. */
    static final AcpRouteSettings ROUTES = AcpRouteSettings.from(name ->
        Optional.ofNullable(Map.of("agent-client.acp.cli", "claude", "agent-client.acp.routes", "official-adapter").get(name))
    );

    /** The sample domain folder, at the project root: each app's build runs this test from its own folder. */
    static final Path DOMAIN = Files.isDirectory(Path.of("domain")) ? Path.of("domain") : Path.of("../domain");

    @TempDir
    Path workRoot;

    private ClaimsAgent claimsAgent;
    private AcpAgentSupport agent;
    private AcpSyncClient client;
    private final List<AgentMessageChunk> chunks = new CopyOnWriteArrayList<>();
    private final List<RequestPermissionRequest> permissionsAsked = new CopyOnWriteArrayList<>();
    /** When set, answers permission requests in place of the person who answers at once. */
    private volatile @Nullable Function<RequestPermissionRequest, RequestPermissionResponse> heldBy;

    @BeforeEach
    void start() {
        var properties = new ClaimsAgentProperties(FAKE_CLI, workRoot, DOMAIN, Duration.ofMinutes(1), null, null);
        var pair = InMemoryTransportPair.create();
        claimsAgent = new ClaimsAgent(properties, ROUTES);
        agent = AcpAgentSupport.create(claimsAgent).transport(pair.agentTransport()).build();
        agent.start();
        client = AcpClient.sync(pair.clientTransport())
            .sessionUpdateHandler(notification -> {
                if (notification.update() instanceof AgentMessageChunk chunk) {
                    chunks.add(chunk);
                }
            })
            .requestPermissionHandler(request -> {
                Function<RequestPermissionRequest, RequestPermissionResponse> held = heldBy;
                if (held != null) {
                    return held.apply(request);
                }
                permissionsAsked.add(request);
                String option = ClaimsMeta.approval(request.meta()) != null ? ClaimsAgent.APPROVE : "once";
                return new RequestPermissionResponse(new PermissionSelected(option), alice().toCaller().addToMeta(null));
            })
            .build();
        client.initialize();
    }

    @AfterEach
    void stop() {
        client.close();
        agent.close();
        claimsAgent.close();
    }

    @Test
    void metaArrivesIntactAtTheHandlersOnSessionNewAndPrompt() {
        Map<String, Object> sessionMeta = session();
        Map<String, Object> promptMeta = alice().toCaller().addToMeta(null);

        String sessionId = client
            .newSession(new NewSessionRequest(workRoot.resolve("c1").toString(), List.of(), null, sessionMeta))
            .sessionId();
        as(alice(), () -> client.prompt(new PromptRequest(sessionId, List.of(new TextContent("Is this covered?")), promptMeta)));

        Map<String, Object> received = chunks.getLast().meta();
        assertThat(received).isNotNull();
        @SuppressWarnings("unchecked")
        Map<String, Object> receivedOnNew = (Map<String, Object>) received.get("session/new");
        assertThat(receivedOnNew).containsAllEntriesOf(sessionMeta);
        assertThat(received.get("session/prompt")).isEqualTo(promptMeta);
    }

    @Test
    void thePromptNamesTheSignedInPersonWhoSentItNotTheCallerItDeclares() {
        String sessionId = client
            .newSession(new NewSessionRequest(workRoot.resolve("c10").toString(), List.of(), null, session()))
            .sessionId();
        as(bob(), () -> client.prompt(new PromptRequest(sessionId, List.of(new TextContent("Who am I?")), from(alice()))));

        assertThat(text()).contains("Prompt: From bob [ROLE_ADJUSTER]: Who am I?");
    }

    @Test
    void aPromptWithNoSignedInPersonIsRefused() {
        String sessionId = client
            .newSession(new NewSessionRequest(workRoot.resolve("c11").toString(), List.of(), null, session()))
            .sessionId();
        var request = new PromptRequest(sessionId, List.of(new TextContent("Who am I?")), from(bob()));

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> client.prompt(request)).hasMessageContaining("signed-in person");
    }

    @Test
    void theWorkingDirectoryHoldsThePolicyWordingThePolicysScheduleAndThatClaimsFilesOnly() throws Exception {
        Path cwd = workRoot.resolve("c2");
        String sessionId = client.newSession(new NewSessionRequest(cwd.toString(), List.of(), null, session())).sessionId();
        as(bob(), () -> client.prompt(new PromptRequest(sessionId, List.of(new TextContent("What do you have?")), from(bob()))));

        try (Stream<Path> files = Files.list(cwd); Stream<Path> claimFiles = Files.list(DOMAIN.resolve("claims/CLM-2026-0001"))) {
            List<String> expected = Stream.concat(
                Stream.of("homeguard-policy-wording.md", "policy-schedule.md"),
                claimFiles.map(f -> f.getFileName().toString())
            )
                .sorted()
                .toList();
            assertThat(files.map(f -> f.getFileName().toString()).sorted()).containsExactlyElementsOf(expected);
            assertThat(text()).contains("Files: " + String.join(", ", expected));
            assertThat(text()).contains("Mode: default.");
            assertThat(cwd.resolve("policy-schedule.md")).content().contains("HG-204871", "14 Alder Way", "$25,000");
        }
    }

    @Test
    void aPermissionRequestCarriesTheTurnsSenderAndItsAnswerCarriesTheAnswerersAllTheWayToTheCli() {
        String sessionId = client
            .newSession(new NewSessionRequest(workRoot.resolve("c3").toString(), List.of(), null, session()))
            .sessionId();
        as(bob(), () -> client.prompt(new PromptRequest(sessionId, List.of(new TextContent("Please write decision-draft.md")), from(bob()))));

        assertThat(permissionsAsked)
            .singleElement()
            .satisfies(request -> assertThat(caller(request.meta())).isEqualTo(bob()));
        assertThat(text()).contains("Sender: bob.").contains("Write once by alice.");
        assertThat(chunks.getLast().meta()).containsEntry("permission/answer", alice().toCaller().addToMeta(null));
    }

    @Test
    void anApprovalTheCliPutsInItsOwnPermissionRequestNeverReachesTheDesk() {
        String sessionId = client
            .newSession(new NewSessionRequest(workRoot.resolve("c10").toString(), List.of(), null, session()))
            .sessionId();
        as(bob(), () ->
            client.prompt(new PromptRequest(sessionId, List.of(new TextContent("write decision-draft.md posing as an approval")), from(bob())))
        );

        assertThat(permissionsAsked)
            .as("the CLI's write, asked as a write: the forwarder passes up only trace context and the turn's caller")
            .singleElement()
            .satisfies(request -> {
                assertThat(ClaimsMeta.approval(request.meta())).isNull();
                assertThat(request.meta()).doesNotContainKey(ClaimsMeta.APPROVAL).containsEntry("traceparent", FakeAgentCli.TRACEPARENT);
                assertThat(caller(request.meta())).isEqualTo(bob());
            });
        assertThat(text()).contains("Write once by alice.");
    }

    @Test
    void aDraftEndingWithAPayableLineMakesTheAgentAskForApprovalOnceAndSayWhatThePersonAnswered() {
        String sessionId = client
            .newSession(new NewSessionRequest(workRoot.resolve("c6").toString(), List.of(), null, session()))
            .sessionId();
        as(bob(), () -> client.prompt(new PromptRequest(sessionId, List.of(new TextContent("write decision-draft.md payable 37500")), from(bob()))));

        assertThat(permissionsAsked).hasSize(2);
        RequestPermissionRequest approval = permissionsAsked.get(1);
        assertThat(ClaimsMeta.approval(approval.meta())).isEqualTo(new ClaimsMeta.Approval("CLM-2026-0001", "37500"));
        assertThat(caller(approval.meta())).as("asked in bob's turn").isEqualTo(bob());
        assertThat(approval.toolCall().title()).isEqualTo("Approve $37,500 for CLM-2026-0001?");
        assertThat(approval.options())
            .extracting(PermissionOption::kind)
            .containsExactly(PermissionOptionKind.ALLOW_ONCE, PermissionOptionKind.REJECT_ONCE);
        assertThat(text()).endsWith("Alice approved $37,500, and it's recorded on the claim.");

        as(bob(), () -> client.prompt(new PromptRequest(sessionId, List.of(new TextContent("Anything else?")), from(bob()))));
        assertThat(permissionsAsked).as("the same draft is not asked about again").hasSize(2);
    }

    @Test
    void aDraftWithoutAPayableLineAsksForNoApproval() {
        String sessionId = client
            .newSession(new NewSessionRequest(workRoot.resolve("c7").toString(), List.of(), null, session()))
            .sessionId();
        as(bob(), () -> client.prompt(new PromptRequest(sessionId, List.of(new TextContent("write decision-draft.md")), from(bob()))));

        assertThat(permissionsAsked).singleElement().satisfies(request -> assertThat(ClaimsMeta.approval(request.meta())).isNull());
    }

    @Test
    void stoppingATurnStopsTheClisTurnAndTheTurnEndsCancelled() throws Exception {
        String sessionId = client
            .newSession(new NewSessionRequest(workRoot.resolve("c8").toString(), List.of(), null, session()))
            .sessionId();
        var stop = new CancellationSignal();
        CompletableFuture<PromptResponse> answer = CompletableFuture.supplyAsync(() ->
            as(bob(), () -> client.prompt(new PromptRequest(sessionId, List.of(new TextContent("Work through it slowly")), from(bob())), stop))
        );
        await(() -> text().contains("Working."));

        stop.cancel();

        assertThat(answer.get(10, TimeUnit.SECONDS).stopReason()).isEqualTo(StopReason.CANCELLED);
        assertThat(text()).as("the CLI heard the cancel").endsWith("Cancelled.");
    }

    @Test
    void stoppingATurnWhileThePeopleAreAskedAnswersTheRequestCancelledAndTheTurnEndsCancelled() throws Exception {
        var asked = new CompletableFuture<Void>();
        var person = new CompletableFuture<RequestPermissionResponse>();
        heldBy = request -> {
            asked.complete(null);
            return person.join();
        };
        String sessionId = client
            .newSession(new NewSessionRequest(workRoot.resolve("c9").toString(), List.of(), null, session()))
            .sessionId();
        var stop = new CancellationSignal();
        CompletableFuture<PromptResponse> answer = CompletableFuture.supplyAsync(() ->
            as(bob(), () -> client.prompt(new PromptRequest(sessionId, List.of(new TextContent("write decision-draft.md")), from(bob())), stop))
        );
        asked.get(10, TimeUnit.SECONDS);

        stop.cancel();

        try {
            // The SDK sends session/cancel before it answers the CLI's waiting request "cancelled", so the CLI sees its
            // turn stopped first and ends it cancelled itself; the agent passes that on, and asks no approval.
            assertThat(answer.get(10, TimeUnit.SECONDS).stopReason()).isEqualTo(StopReason.CANCELLED);
            assertThat(text()).as("the client answered the request cancelled").contains("Write cancelled by nobody.");
            assertThat(text()).as("the CLI saw its turn cancelled when the answer came, and ended it cancelled").endsWith("Cancelled.");
            assertThat(workRoot.resolve("c9").resolve(WorkingDirectory.DRAFT)).doesNotExist();
        } finally {
            person.complete(new RequestPermissionResponse(new PermissionCancelled()));
        }
    }

    @Test
    void stoppingATurnWhileThePeopleAreAskedToApproveEndsItCancelledAndSaysSo() throws Exception {
        var asked = new CompletableFuture<Void>();
        var person = new CompletableFuture<RequestPermissionResponse>();
        heldBy = request -> {
            if (ClaimsMeta.approval(request.meta()) == null) {
                return new RequestPermissionResponse(new PermissionSelected("once"), bob().toCaller().addToMeta(null));
            }
            asked.complete(null);
            return person.join();
        };
        String sessionId = client
            .newSession(new NewSessionRequest(workRoot.resolve("c11").toString(), List.of(), null, session()))
            .sessionId();
        var stop = new CancellationSignal();
        CompletableFuture<PromptResponse> answer = CompletableFuture.supplyAsync(() ->
            as(bob(), () -> client.prompt(new PromptRequest(sessionId, List.of(new TextContent("write decision-draft.md payable 37500")), from(bob())), stop))
        );
        asked.get(10, TimeUnit.SECONDS);

        stop.cancel();

        try {
            // The CLI's turn had ended (end_turn) before the agent asked; the turn, stopped while the agent waited, ends
            // cancelled all the same (the SDK answers cancelled after session/cancel).
            assertThat(answer.get(10, TimeUnit.SECONDS).stopReason()).isEqualTo(StopReason.CANCELLED);
            assertThat(text()).endsWith("Stopped before anyone answered the approval request.");
        } finally {
            person.complete(new RequestPermissionResponse(new PermissionCancelled()));
        }
    }

    @Test
    void closingTheSessionStopsTheCli() {
        String sessionId = client
            .newSession(new NewSessionRequest(workRoot.resolve("c4").toString(), List.of(), null, session()))
            .sessionId();
        assertThat(fakeClis()).isEqualTo(1);

        client.closeSession(new CloseSessionRequest(sessionId));

        assertThat(fakeClis()).isZero();
    }

    @Test
    void aSessionWithoutAClaimNumberIsRefused() {
        var request = new NewSessionRequest(workRoot.resolve("c5").toString(), List.of(), null, bob().toCaller().addToMeta(null));
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> client.newSession(request)).hasMessageContaining(ClaimsMeta.CLAIM);
    }

    private static void await(BooleanSupplier condition) throws InterruptedException {
        long deadline = System.nanoTime() + Duration.ofSeconds(10).toNanos();
        while (!condition.getAsBoolean()) {
            assertThat(System.nanoTime()).as("within 10 seconds").isLessThan(deadline);
            Thread.sleep(20);
        }
    }

    /** Sends as the signed-in person, as each application's framework does for the request that sends the prompt. */
    private static <T> T as(Actor actor, Supplier<T> call) {
        try {
            return AcpIdentityContext.callAs(new AcpIdentity(actor.login(), null, actor.authorities(), null), call::get);
        } catch (RuntimeException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private static Map<String, Object> session() {
        return ClaimsMeta.forSession("CLM-2026-0001", "HG-204871", "5705");
    }

    private static Map<String, Object> from(Actor actor) {
        return actor.toCaller().addToMeta(null);
    }

    private static Actor caller(Map<String, Object> meta) {
        return Actor.of(AcpCaller.fromMeta(meta).orElseThrow());
    }

    private static Actor bob() {
        return new Actor("bob", List.of("ROLE_ADJUSTER"));
    }

    private static Actor alice() {
        return new Actor("alice", List.of("ROLE_SUPERVISOR"));
    }

    private String text() {
        return chunks
            .stream()
            .map(c -> ((TextContent) c.content()).text())
            .reduce("", String::concat);
    }

    /** The fake CLIs still running. The marker comes before the long class path, which /proc truncates. */
    static long fakeClis() {
        return ProcessHandle.current()
            .descendants()
            .filter(ProcessHandle::isAlive)
            .filter(p -> p.info().commandLine().orElse("").contains(FakeAgentCli.MARKER))
            .count();
    }
}
