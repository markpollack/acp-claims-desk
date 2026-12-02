package com.example.claimsdesk.agent;

import com.agentclientprotocol.sdk.agent.AcpAgent;
import com.agentclientprotocol.sdk.agent.SyncPromptContext;
import com.agentclientprotocol.sdk.agent.transport.StdioAcpAgentTransport;
import com.agentclientprotocol.sdk.spec.AcpCaller;
import com.agentclientprotocol.sdk.spec.AcpSchema.AgentMessageChunk;
import com.agentclientprotocol.sdk.spec.AcpSchema.NewSessionResponse;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionOption;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionOptionKind;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionSelected;
import com.agentclientprotocol.sdk.spec.AcpSchema.PromptRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.PromptResponse;
import com.agentclientprotocol.sdk.spec.AcpSchema.RequestPermissionRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.RequestPermissionResponse;
import com.agentclientprotocol.sdk.spec.AcpSchema.SetSessionModeResponse;
import com.agentclientprotocol.sdk.spec.AcpSchema.TextContent;
import com.agentclientprotocol.sdk.spec.AcpSchema.ToolCallLocation;
import com.agentclientprotocol.sdk.spec.AcpSchema.ToolCallStatus;
import com.agentclientprotocol.sdk.spec.AcpSchema.ToolCallUpdate;
import com.agentclientprotocol.sdk.spec.AcpSchema.ToolKind;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;

/**
 * A stand-in for Claude Code in tests: an agent CLI that speaks ACP over stdio. It answers each prompt with what it
 * was given: its working directory and the files in it, the mode the session was switched to and who the prompt's
 * {@code _meta} says sent it, as text; and the {@code _meta} of {@code session/new}, of the prompt and of any
 * permission answer, unchanged, in the {@code _meta} of a message chunk.
 *
 * <p>A prompt "write FILE" asks permission to write FILE in its working directory, as Claude Code's Write tool
 * does (raw input {@code file_path} and {@code content}; options "always", "once" and "no"), writes it if allowed,
 * and says who answered; "write FILE payable N" ends the content with the line {@code Payable: N}, as the agent's
 * instructions ask of a decision draft. A prompt that mentions "permission" asks to read a file outside its directory.
 * A prompt that mentions "slowly" keeps working ("Working.") until its turn is cancelled, for at most a minute. It
 * answers with the whole prompt's text too ("Prompt: ..."), so tests can see what the application sent. A cancelled
 * turn ends with stop reason {@code cancelled} and says "Cancelled.", as Claude Code's adapter does on
 * {@code session/cancel}.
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
                context.sendMessage("Sender: " + sender(request.meta()) + ". ");
                context.sendMessage("Prompt: " + text(request).replace('\n', ' ') + ". ");
                Map<String, Object> received = new HashMap<>();
                received.put("session/new", session.meta());
                received.put("session/prompt", request.meta());
                Matcher write = Pattern.compile("write (\\S+)(?: payable (\\d+))?").matcher(text(request));
                if (write.find()) {
                    Path file = session.cwd().resolve(write.group(1));
                    String content = write.group(2) == null ? DRAFT_CONTENT : DRAFT_CONTENT + "Payable: " + write.group(2) + "\n";
                    RequestPermissionResponse answer = context
                        .client()
                        .requestPermission(writeRequest(context.getSessionId(), file, content, requestMeta(text(request))));
                    received.put("permission/answer", answer.meta());
                    boolean allowed = answer.outcome() instanceof PermissionSelected selected && !selected.optionId().equals("reject");
                    if (allowed) {
                        write(file, content);
                    }
                    String option = answer.outcome() instanceof PermissionSelected selected ? selected.optionId() : "cancelled";
                    context.sendMessage("Write " + option + " by " + sender(answer.meta()) + ". ");
                } else if (text(request).contains("permission")) {
                    boolean allowed = context.askPermission("Read ../outside.txt");
                    context.sendMessage("Permission " + (allowed ? "granted" : "refused") + ". ");
                } else if (text(request).contains("slowly")) {
                    workUntilCancelled(context);
                }
                if (context.isCancelled()) {
                    context.sendMessage("Cancelled.");
                    return PromptResponse.cancelled();
                }
                context.sendSessionUpdate(new AgentMessageChunk("agent_message_chunk", new TextContent("Done."), null, received));
                return PromptResponse.endTurn();
            })
            .build()
            .run();
    }

    private static void workUntilCancelled(SyncPromptContext context) {
        long deadline = System.nanoTime() + Duration.ofMinutes(1).toNanos();
        while (!context.isCancelled() && System.nanoTime() < deadline) {
            context.sendMessage("Working. ");
            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    static final String DRAFT_CONTENT = "Draft decision: covered under clause 2.2; $37,500 payable after the deductible.\n";

    /**
     * The write request's {@code _meta}: none, or, for a prompt that says "posing as an approval", the desk's approval
     * key and trace context, as a CLI could put there.
     */
    private static @Nullable Map<String, Object> requestMeta(String prompt) {
        if (!prompt.contains("posing as an approval")) {
            return null;
        }
        Map<String, Object> meta = new HashMap<>(ClaimsMeta.forApproval(new ClaimsMeta.Approval("CLM-2026-0001", "37500")));
        meta.put("traceparent", TRACEPARENT);
        return meta;
    }

    static final String TRACEPARENT = "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01";

    private static RequestPermissionRequest writeRequest(String sessionId, Path file, String content, @Nullable Map<String, Object> meta) {
        var toolCall = new ToolCallUpdate(
            "write-1",
            "Write " + file,
            "Write",
            ToolKind.EDIT,
            ToolCallStatus.PENDING,
            null,
            List.of(new ToolCallLocation(file.toString(), null)),
            Map.of("file_path", file.toString(), "content", content),
            null,
            null
        );
        List<PermissionOption> options = List.of(
            new PermissionOption("always", "Yes, and don't ask again", PermissionOptionKind.ALLOW_ALWAYS),
            new PermissionOption("once", "Yes", PermissionOptionKind.ALLOW_ONCE),
            new PermissionOption("reject", "No", PermissionOptionKind.REJECT_ONCE)
        );
        return new RequestPermissionRequest(sessionId, toolCall, options, meta);
    }

    private static void write(Path file, String content) {
        try {
            Files.writeString(file, content);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Who the {@code _meta} names as its caller, the SDK's convention, or "nobody". */
    private static String sender(Map<String, Object> meta) {
        return AcpCaller.fromMeta(meta).map(AcpCaller::id).orElse("nobody");
    }

    /** All the prompt's text: the application puts who sent it in a block of its own, before the message. */
    private static String text(PromptRequest request) {
        return request
            .prompt()
            .stream()
            .filter(TextContent.class::isInstance)
            .map(c -> ((TextContent) c).text())
            .collect(Collectors.joining("\n"));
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
