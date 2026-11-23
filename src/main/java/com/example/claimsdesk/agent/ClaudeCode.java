package com.example.claimsdesk.agent;

import com.agentclientprotocol.sdk.agent.SyncPromptContext;
import com.agentclientprotocol.sdk.client.AcpClient;
import com.agentclientprotocol.sdk.client.AcpSyncClient;
import com.agentclientprotocol.sdk.client.transport.AgentParameters;
import com.agentclientprotocol.sdk.client.transport.StdioAcpClientTransport;
import com.agentclientprotocol.sdk.spec.AcpSchema.CancelNotification;
import com.agentclientprotocol.sdk.spec.AcpSchema.NewSessionRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.PromptRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.PromptResponse;
import com.agentclientprotocol.sdk.spec.AcpSchema.RequestPermissionRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.RequestPermissionResponse;
import com.agentclientprotocol.sdk.spec.AcpSchema.SessionNotification;
import com.agentclientprotocol.sdk.spec.AcpSchema.SetSessionModeRequest;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * One Claude Code process, through its ACP adapter over stdio, with one session in one conversation's working
 * directory. The agent class is Claude Code's ACP client: a prompt goes down to Claude Code, and Claude Code's session
 * updates and permission requests go back up through the context of the prompt turn they belong to.
 */
final class ClaudeCode implements AutoCloseable {

    private static final Logger LOG = LoggerFactory.getLogger(ClaudeCode.class);

    private final AcpSyncClient client;
    private volatile @Nullable SyncPromptContext turn;
    private @Nullable String sessionId;

    private ClaudeCode(ClaimsAgentProperties properties) {
        List<String> command = properties.command();
        AgentParameters cli = AgentParameters.builder(command.get(0)).args(command.subList(1, command.size())).build();
        this.client = AcpClient.sync(new StdioAcpClientTransport(cli))
            .requestTimeout(properties.startTimeout())
            .sessionUpdateHandler(this::update)
            .requestPermissionHandler(this::requestPermission)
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

    /** Sends one prompt to Claude Code, with its {@code _meta} unchanged, and returns once its turn has ended. */
    PromptResponse prompt(PromptRequest request, SyncPromptContext context) {
        this.turn = context;
        context.onCancel(() -> client.async().cancel(new CancelNotification(sessionId())).subscribe());
        try {
            return client.prompt(new PromptRequest(sessionId(), request.prompt(), request.meta()));
        } finally {
            this.turn = null;
        }
    }

    private void update(SessionNotification notification) {
        SyncPromptContext context = turn;
        if (context != null) {
            context.sendSessionUpdate(notification.update());
        }
    }

    private RequestPermissionResponse requestPermission(RequestPermissionRequest request) {
        SyncPromptContext context = turn;
        if (context == null) {
            throw new IllegalStateException("Claude Code asked for permission outside a prompt turn");
        }
        LOG.info("Claude Code asks permission for {}: {}", request.toolCall().title(), request.toolCall().rawInput());
        return context.client().requestPermission(request);
    }

    /** Ends Claude Code: closes its input, then stops the process if it has not exited. */
    @Override
    public void close() {
        client.closeGracefully();
        LOG.info("Claude Code session {} stopped", sessionId);
    }
}
