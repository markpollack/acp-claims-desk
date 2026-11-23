package com.example.claimsdesk.agent;

import com.agentclientprotocol.sdk.agent.AcpAgent;
import com.agentclientprotocol.sdk.agent.transport.StdioAcpAgentTransport;
import com.agentclientprotocol.sdk.spec.AcpSchema.AgentMessageChunk;
import com.agentclientprotocol.sdk.spec.AcpSchema.NewSessionResponse;
import com.agentclientprotocol.sdk.spec.AcpSchema.PromptResponse;
import com.agentclientprotocol.sdk.spec.AcpSchema.SetSessionModeResponse;
import com.agentclientprotocol.sdk.spec.AcpSchema.TextContent;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * A stand-in for Claude Code in tests: an agent CLI that speaks ACP over stdio. It answers each prompt with what it
 * was given: its working directory and the files in it, as text, and the {@code _meta} of {@code session/new} and
 * of the prompt, unchanged, in the {@code _meta} of a message chunk, and the mode the session was switched to. A prompt that mentions "permission" asks for
 * permission first and says what the answer was.
 */
public final class FakeAgentCli {

    /** On the command line, so tests can find the running fakes. */
    public static final String MARKER = "-Dclaimsdesk.fake-agent-cli=true";

    record Session(Path cwd, Map<String, Object> meta, AtomicReference<String> mode) {}

    public static void main(String[] args) {
        Map<String, Session> sessions = new ConcurrentHashMap<>();
        AcpAgent.sync(new StdioAcpAgentTransport())
            .newSessionHandler(request -> {
                String id = UUID.randomUUID().toString();
                sessions.put(
                    id,
                    new Session(Path.of(request.cwd()), request.meta() == null ? Map.of() : request.meta(), new AtomicReference<>("none"))
                );
                return new NewSessionResponse(id);
            })
            .setSessionModeHandler(request -> {
                sessions.get(request.sessionId()).mode().set(request.modeId());
                return new SetSessionModeResponse();
            })
            .promptHandler((request, context) -> {
                Session session = sessions.get(context.getSessionId());
                context.sendMessage("Fake agent in " + session.cwd().getFileName() + ". ");
                context.sendMessage("Files: " + files(session.cwd()) + ". ");
                context.sendMessage("Mode: " + session.mode().get() + ". ");
                if (request.text().contains("permission")) {
                    boolean allowed = context.askPermission("Read ../outside.txt");
                    context.sendMessage("Permission " + (allowed ? "granted" : "refused") + ". ");
                }
                Map<String, Object> received = new HashMap<>();
                received.put("session/new", session.meta());
                received.put("session/prompt", request.meta());
                context.sendSessionUpdate(new AgentMessageChunk("agent_message_chunk", new TextContent("Done."), null, received));
                return PromptResponse.endTurn();
            })
            .build()
            .run();
    }

    private static String files(Path directory) {
        try (Stream<Path> files = Files.list(directory)) {
            return files
                .map(f -> f.getFileName().toString())
                .sorted()
                .collect(Collectors.joining(", "));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
