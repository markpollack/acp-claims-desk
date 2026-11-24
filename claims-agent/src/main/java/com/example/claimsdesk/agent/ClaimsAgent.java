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
 * <p>A new session prepares the conversation's working directory (the policy wording, the policy's schedule and the
 * claim's files) and starts a Claude Code session there. Each prompt goes to that Claude Code session, and its
 * updates, tool calls and permission requests come back through the prompt's context.
 *
 * <p>Who is asking travels in {@code _meta}. A handler that declares an {@link Actor} parameter gets the sender of
 * the request it is handling ({@link ActorResolver}), so in a shared conversation each prompt has its own sender.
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
    public NewSessionResponse newSession(NewSessionRequest request, Actor actor) {
        String claimNumber = ClaimsMeta.claimNumber(request.meta());
        String policyNumber = ClaimsMeta.policyNumber(request.meta());
        LOG.info("New conversation about {} for {}", claimNumber, actor.login());
        Path workingDirectory = WorkingDirectory.prepare(Path.of(request.cwd()), properties.domainDir(), claimNumber, policyNumber);
        ClaudeCode claudeCode = ClaudeCode.start(properties, workingDirectory, instructions(claimNumber), request.meta());
        conversations.put(claudeCode.sessionId(), claudeCode);
        return new NewSessionResponse(claudeCode.sessionId());
    }

    @Prompt
    public PromptResponse prompt(PromptRequest request, Actor actor, SyncPromptContext context) {
        LOG.info("Prompt in {} from {}", context.getSessionId(), actor.login());
        return conversation(context.getSessionId()).prompt(request, actor, context);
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

    private String instructions(String claimNumber) {
        return """
        You assist insurance claims adjusters with claim %s. Each message starts with who sent it. The working \
        directory holds the policy wording (homeguard-policy-wording.md), the policy's schedule (%s: the \
        policyholder, the insured home, the period of cover, the deductible and the limit per peril) and the claim's \
        files: claim.md, the claim record and its evidence index, and one file per piece of evidence. Answer from \
        those files only, and never change them. Cite the policy clauses you rely on by number, for example \
        "clause 2.1", and name the files you used. Say what is missing when the evidence does not settle a question. \
        Your answers are shown as Markdown: use short paragraphs, headings, bulleted lists and bold, and no tables. \
        When asked to draft the decision, write it with the Write tool to %s in the working directory, and to no \
        other file; writing asks the adjuster's permission. A draft is not an approval: you never approve or decline \
        a claim. A person records the decision, and an adjuster may approve at most $%s after the deductible; above \
        that the supervisor approves.""".formatted(
            claimNumber,
            WorkingDirectory.SCHEDULE,
            WorkingDirectory.DRAFT,
            "%,.0f".formatted(properties.adjusterLimit())
        );
    }
}
