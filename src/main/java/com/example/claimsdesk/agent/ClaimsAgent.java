package com.example.claimsdesk.agent;

import com.agentclientprotocol.sdk.agent.SyncPromptContext;
import com.agentclientprotocol.sdk.annotation.AcpAgent;
import com.agentclientprotocol.sdk.annotation.CloseSession;
import com.agentclientprotocol.sdk.annotation.NewSession;
import com.agentclientprotocol.sdk.annotation.Prompt;
import com.agentclientprotocol.sdk.annotation.SessionId;
import com.agentclientprotocol.sdk.error.AcpErrorCodes;
import com.agentclientprotocol.sdk.error.AcpProtocolException;
import com.agentclientprotocol.sdk.spec.AcpSchema.CloseSessionResponse;
import com.agentclientprotocol.sdk.spec.AcpSchema.NewSessionRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.NewSessionResponse;
import com.agentclientprotocol.sdk.spec.AcpSchema.PromptRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.PromptResponse;
import java.nio.file.Path;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The claims desk's agent: one conversation about one claim, worked by Claude Code.
 *
 * <p>A new session prepares the conversation's working directory (the policy wording and that claim's files) and
 * starts a Claude Code session there. Each prompt goes to that Claude Code session, and its updates, tool calls and
 * permission requests come back through the prompt's context. Who is asking travels in {@code _meta}, on
 * {@code session/new} and on every {@code session/prompt}.
 */
@AcpAgent(name = "claims-desk-agent", version = "0.1")
public class ClaimsAgent implements AutoCloseable {

    private static final Logger LOG = LoggerFactory.getLogger(ClaimsAgent.class);

    private final ClaimsAgentProperties properties;
    private final Map<String, ClaudeCode> conversations = new ConcurrentHashMap<>();

    public ClaimsAgent(ClaimsAgentProperties properties) {
        this.properties = properties;
    }

    @NewSession
    public NewSessionResponse newSession(NewSessionRequest request) {
        String claimNumber = ClaimsMeta.claimNumber(request.meta());
        LOG.info("New conversation about {} for {}", claimNumber, ClaimsMeta.actor(request.meta()));
        Path workingDirectory = WorkingDirectory.prepare(Path.of(request.cwd()), properties.domainDir(), claimNumber);
        ClaudeCode claudeCode = ClaudeCode.start(properties, workingDirectory, instructions(claimNumber), request.meta());
        conversations.put(claudeCode.sessionId(), claudeCode);
        return new NewSessionResponse(claudeCode.sessionId());
    }

    @Prompt
    public PromptResponse prompt(PromptRequest request, SyncPromptContext context) {
        LOG.info("Prompt in {} from {}", context.getSessionId(), ClaimsMeta.actor(request.meta()));
        return conversation(context.getSessionId()).prompt(request, context);
    }

    @CloseSession
    public CloseSessionResponse closeSession(@SessionId String sessionId) {
        ClaudeCode claudeCode = conversations.remove(sessionId);
        if (claudeCode != null) {
            claudeCode.close();
        }
        return new CloseSessionResponse();
    }

    /** Stops every Claude Code process still running, when the application stops. */
    @Override
    public void close() {
        conversations.keySet().forEach(this::closeSession);
    }

    private ClaudeCode conversation(String sessionId) {
        ClaudeCode claudeCode = conversations.get(sessionId);
        if (claudeCode == null) {
            throw new AcpProtocolException(AcpErrorCodes.RESOURCE_NOT_FOUND, "No conversation " + sessionId);
        }
        return claudeCode;
    }

    private static String instructions(String claimNumber) {
        return """
        You assist an insurance claims adjuster with claim %s. The working directory holds the policy wording \
        (homeguard-policy-wording.md) and the claim's files: claim.md, the claim record and its evidence index, and \
        one file per piece of evidence. Answer from those files only. Cite the policy clauses you rely on by number, \
        for example "clause 2.1", and name the evidence files you used. Say what is missing when the evidence does \
        not settle a question. You never approve or decline a claim yourself: the adjuster decides.""".formatted(claimNumber);
    }
}
