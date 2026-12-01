package com.example.claimsdesk.agent;

import com.agentclientprotocol.sdk.agent.SyncPromptContext;
import com.agentclientprotocol.sdk.client.AcpClient;
import com.agentclientprotocol.sdk.client.AcpSyncClient;
import com.agentclientprotocol.sdk.client.transport.AgentParameters;
import com.agentclientprotocol.sdk.client.transport.StdioAcpClientTransport;
import com.agentclientprotocol.sdk.forward.AcpForwarder;
import com.agentclientprotocol.sdk.spec.AcpCaller;
import com.agentclientprotocol.sdk.spec.AcpSchema.ContentBlock;
import com.agentclientprotocol.sdk.spec.AcpSchema.NewSessionRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionSelected;
import com.agentclientprotocol.sdk.spec.AcpSchema.PromptRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.PromptResponse;
import com.agentclientprotocol.sdk.spec.AcpSchema.RequestPermissionRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.RequestPermissionResponse;
import com.agentclientprotocol.sdk.spec.AcpSchema.SetSessionModeRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.TextContent;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * One Claude Code process, through its ACP adapter over stdio, with one session in one conversation's working
 * directory. The agent class is Claude Code's ACP client, and the SDK's {@link AcpForwarder} joins the two: during a
 * prompt turn, Claude Code's session updates and permission requests go up through the turn they belong to, a
 * permission request with the turn's caller, and the answer comes back down with the caller of the person who
 * answered. Cancelling the turn cancels Claude Code's.
 */
final class ClaudeCode implements AutoCloseable {

    private static final Logger LOG = LoggerFactory.getLogger(ClaudeCode.class);

    private final AcpForwarder forwarder = AcpForwarder.create();
    private final AcpSyncClient client;
    private @Nullable String sessionId;

    private ClaudeCode(ClaimsAgentProperties properties) {
        List<String> command = properties.command();
        AgentParameters cli = AgentParameters.builder(command.get(0)).args(command.subList(1, command.size())).build();
        Function<RequestPermissionRequest, RequestPermissionResponse> forward = forwarder.syncRequestPermissionHandler();
        this.client = AcpClient.sync(new StdioAcpClientTransport(cli))
            .requestTimeout(properties.turnTimeout())
            .sessionUpdateHandler(forwarder.syncSessionUpdateHandler())
            .requestPermissionHandler(request -> requestPermission(request, forward))
            .build();
    }

    static ClaudeCode start(
        ClaimsAgentProperties properties,
        Path workingDirectory,
        String instructions,
        @Nullable Map<String, Object> meta
    ) {
        ClaudeCode claudeCode = new ClaudeCode(properties);
        try {
            claudeCode.client.initialize();
            Map<String, Object> sessionMeta = new HashMap<>(meta == null ? Map.of() : meta);
            sessionMeta.put("systemPrompt", Map.of("append", instructions));
            sessionMeta.put("claudeCode", Map.of("options", Map.of("settingSources", properties.settingSources())));
            var request = new NewSessionRequest(workingDirectory.toString(), List.of(), null, sessionMeta);
            claudeCode.sessionId = claudeCode.client.newSession(request).sessionId();
            claudeCode.client.setSessionMode(new SetSessionModeRequest(claudeCode.sessionId, properties.permissionMode(), null));
            LOG.info("Claude Code session {} in {}, mode {}", claudeCode.sessionId, workingDirectory, properties.permissionMode());
            return claudeCode;
        } catch (RuntimeException e) {
            claudeCode.close();
            throw e;
        }
    }

    String sessionId() {
        return Objects.requireNonNull(sessionId);
    }

    /**
     * Sends one prompt to Claude Code, with its {@code _meta} unchanged and a first line saying who sent it, and returns
     * once its turn has ended.
     */
    PromptResponse prompt(PromptRequest request, Actor actor, SyncPromptContext context) {
        List<ContentBlock> prompt = new ArrayList<>();
        prompt.add(new TextContent("From " + actor.login() + " " + actor.authorities() + ":"));
        prompt.addAll(request.prompt());
        return forwarder.forward(context, client, new PromptRequest(sessionId(), prompt, request.meta()));
    }

    /** Forwards Claude Code's permission request up, never as an approval request: only the agent class asks those. */
    private static RequestPermissionResponse requestPermission(
        RequestPermissionRequest request,
        Function<RequestPermissionRequest, RequestPermissionResponse> forward
    ) {
        LOG.info("Claude Code asks permission for {}", request.toolCall().title());
        Map<String, Object> meta = request.meta();
        if (meta != null && meta.containsKey(ClaimsMeta.APPROVAL)) {
            meta = new HashMap<>(meta);
            meta.remove(ClaimsMeta.APPROVAL);
        }
        RequestPermissionResponse answer = forward.apply(
            new RequestPermissionRequest(request.sessionId(), request.toolCall(), request.options(), meta)
        );
        String option = answer.outcome() instanceof PermissionSelected selected ? selected.optionId() : "cancelled";
        String answeredBy = AcpCaller.fromMeta(answer.meta()).map(AcpCaller::id).orElse("nobody");
        LOG.info("Permission for {}: {} by {}", request.toolCall().title(), option, answeredBy);
        return answer;
    }

    /** Ends Claude Code: closes its input, then stops the process if it has not exited. */
    @Override
    public void close() {
        client.closeGracefully();
        LOG.info("Claude Code session {} stopped", sessionId);
    }
}
