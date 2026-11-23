package com.example.claimsdesk.agent;

import static org.assertj.core.api.Assertions.assertThat;

import com.agentclientprotocol.sdk.agent.support.AcpAgentSupport;
import com.agentclientprotocol.sdk.client.AcpClient;
import com.agentclientprotocol.sdk.client.AcpSyncClient;
import com.agentclientprotocol.sdk.spec.AcpSchema.AgentMessageChunk;
import com.agentclientprotocol.sdk.spec.AcpSchema.CloseSessionRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.NewSessionRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionSelected;
import com.agentclientprotocol.sdk.spec.AcpSchema.PromptRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.RequestPermissionResponse;
import com.agentclientprotocol.sdk.spec.AcpSchema.TextContent;
import com.agentclientprotocol.sdk.test.InMemoryTransportPair;
import com.example.claimsdesk.agent.ClaimsMeta.Actor;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Stream;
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

    @TempDir
    Path workRoot;

    private ClaimsAgent claimsAgent;
    private AcpAgentSupport agent;
    private AcpSyncClient client;
    private final List<AgentMessageChunk> chunks = new CopyOnWriteArrayList<>();
    private final List<String> permissionsAsked = new CopyOnWriteArrayList<>();

    @BeforeEach
    void start() {
        var properties = new ClaimsAgentProperties(FAKE_CLI, List.of(), null, workRoot, Path.of("domain"), Duration.ofMinutes(1), null);
        var pair = InMemoryTransportPair.create();
        claimsAgent = new ClaimsAgent(properties);
        agent = AcpAgentSupport.create(claimsAgent).transport(pair.agentTransport()).build();
        agent.start();
        client = AcpClient.sync(pair.clientTransport())
            .sessionUpdateHandler(notification -> {
                if (notification.update() instanceof AgentMessageChunk chunk) {
                    chunks.add(chunk);
                }
            })
            .requestPermissionHandler(request -> {
                permissionsAsked.add(request.toolCall().title());
                return new RequestPermissionResponse(new PermissionSelected(request.options().getFirst().optionId()));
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
        Map<String, Object> sessionMeta = ClaimsMeta.forSession("CLM-2026-0001", new Actor("bob", List.of("ROLE_ADJUSTER", "ROLE_USER")));
        Map<String, Object> promptMeta = ClaimsMeta.forPrompt(new Actor("alice", List.of("ROLE_SUPERVISOR")));

        String sessionId = client
            .newSession(new NewSessionRequest(workRoot.resolve("c1").toString(), List.of(), null, sessionMeta))
            .sessionId();
        client.prompt(new PromptRequest(sessionId, List.of(new TextContent("Is this covered?")), promptMeta));

        Map<String, Object> received = chunks.getLast().meta();
        assertThat(received).isNotNull();
        @SuppressWarnings("unchecked")
        Map<String, Object> receivedOnNew = (Map<String, Object>) received.get("session/new");
        assertThat(receivedOnNew).containsAllEntriesOf(sessionMeta);
        assertThat(received.get("session/prompt")).isEqualTo(promptMeta);
    }

    @Test
    void theWorkingDirectoryHoldsThePolicyWordingAndThatClaimsFilesOnly() throws Exception {
        Path cwd = workRoot.resolve("c2");
        String sessionId = client
            .newSession(new NewSessionRequest(cwd.toString(), List.of(), null, ClaimsMeta.forSession("CLM-2026-0001", bob())))
            .sessionId();
        client.prompt(new PromptRequest(sessionId, List.of(new TextContent("What do you have?")), ClaimsMeta.forPrompt(bob())));

        try (Stream<Path> files = Files.list(cwd); Stream<Path> claimFiles = Files.list(Path.of("domain/claims/CLM-2026-0001"))) {
            List<String> expected = Stream.concat(Stream.of("homeguard-policy-wording.md"), claimFiles.map(f -> f.getFileName().toString()))
                .sorted()
                .toList();
            assertThat(files.map(f -> f.getFileName().toString()).sorted()).containsExactlyElementsOf(expected);
            assertThat(text()).contains("Files: " + String.join(", ", expected));
            assertThat(text()).contains("Mode: default.");
        }
    }

    @Test
    void aPermissionRequestFromTheCliReachesTheClientAndItsAnswerGoesBack() {
        String sessionId = client
            .newSession(
                new NewSessionRequest(workRoot.resolve("c3").toString(), List.of(), null, ClaimsMeta.forSession("CLM-2026-0001", bob()))
            )
            .sessionId();
        client.prompt(new PromptRequest(sessionId, List.of(new TextContent("Ask permission first")), ClaimsMeta.forPrompt(bob())));

        assertThat(permissionsAsked).containsExactly("Read ../outside.txt");
        assertThat(text()).contains("Permission granted.");
    }

    @Test
    void closingTheSessionStopsTheCli() {
        String sessionId = client
            .newSession(
                new NewSessionRequest(workRoot.resolve("c4").toString(), List.of(), null, ClaimsMeta.forSession("CLM-2026-0001", bob()))
            )
            .sessionId();
        assertThat(fakeClis()).isEqualTo(1);

        client.closeSession(new CloseSessionRequest(sessionId));

        assertThat(fakeClis()).isZero();
    }

    @Test
    void aSessionWithoutAClaimNumberIsRefused() {
        var request = new NewSessionRequest(workRoot.resolve("c5").toString(), List.of(), null, ClaimsMeta.forPrompt(bob()));
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> client.newSession(request)).hasMessageContaining(ClaimsMeta.CLAIM);
    }

    private static Actor bob() {
        return new Actor("bob", List.of("ROLE_ADJUSTER"));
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
