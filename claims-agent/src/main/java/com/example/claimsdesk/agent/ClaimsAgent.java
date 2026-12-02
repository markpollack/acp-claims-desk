package com.example.claimsdesk.agent;

import com.agentclientprotocol.sdk.agent.SyncPromptContext;
import com.agentclientprotocol.sdk.annotation.AcpAgent;
import com.agentclientprotocol.sdk.annotation.CloseSession;
import com.agentclientprotocol.sdk.annotation.NewSession;
import com.agentclientprotocol.sdk.annotation.Prompt;
import com.agentclientprotocol.sdk.annotation.SessionId;
import com.agentclientprotocol.sdk.forward.AcpForwarder;
import com.agentclientprotocol.sdk.error.AcpErrorCodes;
import com.agentclientprotocol.sdk.error.AcpProtocolException;
import com.agentclientprotocol.sdk.identity.AcpIdentity;
import com.agentclientprotocol.sdk.spec.AcpCaller;
import com.agentclientprotocol.sdk.spec.AcpSchema.CloseSessionResponse;
import com.agentclientprotocol.sdk.spec.AcpSchema.ContentBlock;
import com.agentclientprotocol.sdk.spec.AcpSchema.NewSessionRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.NewSessionResponse;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionOption;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionOptionKind;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionSelected;
import com.agentclientprotocol.sdk.spec.AcpSchema.PromptRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.PromptResponse;
import com.agentclientprotocol.sdk.spec.AcpSchema.RequestPermissionRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.RequestPermissionResponse;
import com.agentclientprotocol.sdk.spec.AcpSchema.StopReason;
import com.agentclientprotocol.sdk.spec.AcpSchema.TextContent;
import com.agentclientprotocol.sdk.spec.AcpSchema.ToolCallContentBlock;
import com.agentclientprotocol.sdk.spec.AcpSchema.ToolCallStatus;
import com.agentclientprotocol.sdk.spec.AcpSchema.ToolCallUpdate;
import com.agentclientprotocol.sdk.spec.AcpSchema.ToolKind;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import io.github.markpollack.agents.client.acp.AcpCli;
import io.github.markpollack.agents.client.acp.AcpRoute;
import io.github.markpollack.agents.client.acp.AcpRouteConnection;
import io.github.markpollack.agents.client.acp.AcpRouteRequest;
import io.github.markpollack.agents.client.acp.AcpRouteSettings;
import io.github.markpollack.agents.client.acp.AcpRoutes;
import io.github.markpollack.agents.client.acp.AcpSessionOptions;
import io.github.markpollack.agents.client.acp.CodexAcpBackend;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The claims desk's agent: one conversation about one claim, worked by an agent CLI (Claude Code or Codex) that
 * Agent Client's ACP route layer connects to.
 *
 * <p>A new session prepares the conversation's working directory (the policy wording, the policy's schedule and the
 * claim's files) and opens a session of the configured CLI there ({@link AcpRoutes#connect}), with the claim's
 * instructions, the operator's own CLI settings kept out, and the CLI asking before it acts. Which CLI, and by which
 * route, is configuration ({@code agent-client.acp.*}, {@link AcpRouteSettings}); nothing here names a CLI. Each prompt
 * goes to that session through the SDK's {@link AcpForwarder}, so the CLI's updates, tool calls and permission
 * requests come back through the prompt's turn, a permission request with the turn's caller, and the answer goes back
 * down with the caller of the person who answered. Stopping the turn stops the CLI's.
 *
 * <p>Who is asking: the SDK hands each handler the signed-in user the application's framework authenticated
 * ({@link AcpIdentity}), the person who sent that very prompt even when it waited behind someone else's turn, so in a
 * shared conversation each prompt has its own sender, with their roles. The prompt also names that person as its
 * {@link AcpCaller}, which the SDK passes on to the permission requests the turn makes.
 *
 * <p>The agent never approves. When the CLI's turn has written a new decision draft that ends with a
 * {@code Payable: <amount>} line, this class asks the people in the conversation, with its own ACP permission request
 * ({@link ClaimsMeta#APPROVAL}), to approve that amount, and then says in the conversation what they answered. The
 * application decides who may answer and records the decision itself; the amount is a proposal it checks.
 *
 * <p>Stopping a turn ({@code session/cancel}) stops the CLI's turn too, and the turn ends with stop reason
 * {@code cancelled}; an approval request still waiting is answered "cancelled" by the application.
 */
@AcpAgent(name = "claims-desk-agent", version = "0.1")
public class ClaimsAgent implements AutoCloseable {

    private static final Logger LOG = LoggerFactory.getLogger(ClaimsAgent.class);

    static final String APPROVE = "approve";
    static final String DECLINE = "decline";
    private static final Pattern PAYABLE = Pattern.compile("(?m)^Payable:\\s*(\\d+)\\s*$");

    /**
     * One conversation: its CLI session (and the forwarder that joins it to this agent's turns), its directory, its
     * claim, and the last draft it asked to approve.
     */
    private record Conversation(
        AcpRouteConnection cli,
        AcpForwarder forwarder,
        Path workingDirectory,
        String claimNumber,
        AtomicReference<String> askedDraft
    ) {}

    private final ClaimsAgentProperties properties;
    private final AcpRouteSettings routes;
    private final Map<String, Conversation> conversations = new ConcurrentHashMap<>();

    /**
     * @param properties the desk's agent settings, {@code claims-desk.agent.*}
     * @param routes which agent CLI to open and by which routes, {@code agent-client.acp.*}
     */
    public ClaimsAgent(ClaimsAgentProperties properties, AcpRouteSettings routes) {
        this.properties = properties;
        this.routes = routes;
    }

    @NewSession
    public NewSessionResponse newSession(NewSessionRequest request, @Nullable AcpIdentity identity) {
        String claimNumber = ClaimsMeta.claimNumber(request.meta());
        String policyNumber = ClaimsMeta.policyNumber(request.meta());
        String payableMaximum = ClaimsMeta.payableMaximum(request.meta());
        LOG.info("New conversation about {} for {}", claimNumber, identity == null ? "nobody signed in" : identity.subject());
        Path workingDirectory = WorkingDirectory.prepare(Path.of(request.cwd()), properties.domainDir(), claimNumber, policyNumber);
        AcpForwarder forwarder = AcpForwarder.create();
        Function<RequestPermissionRequest, RequestPermissionResponse> forward = forwarder.syncRequestPermissionHandler();
        AcpRouteRequest.Builder route = request()
            .workingDirectory(workingDirectory)
            .options(
                AcpSessionOptions.builder()
                    .extraInstructions(instructions(claimNumber, payableMaximum))
                    .operatorSettings(false)
                    .askBeforeActing(true)
                    .build()
            )
            .sessionMeta(request.meta() == null ? Map.of() : request.meta())
            .requestTimeout(properties.turnTimeout())
            .sessionUpdates(forwarder.syncSessionUpdateHandler())
            .permissions(asked -> requestPermission(asked, forward));
        if (identity != null && AcpCaller.fromMeta(request.meta()).isEmpty()) {
            route.caller(Actor.of(identity.subject(), identity.authorities()).toCaller());
        }
        AcpRouteConnection cli = withOwnClassLoader(() -> AcpRoutes.connect(route.build()));
        LOG.info("{} session {} in {}, by the {} route", cli.cli().name(), cli.sessionId(), workingDirectory, cli.route());
        conversations.put(cli.sessionId(), new Conversation(cli, forwarder, workingDirectory, claimNumber, new AtomicReference<>()));
        return new NewSessionResponse(cli.sessionId());
    }

    @Prompt
    public PromptResponse prompt(PromptRequest request, SyncPromptContext context) {
        AcpIdentity identity = context.getIdentity();
        if (identity == null) {
            throw new AcpProtocolException(AcpErrorCodes.INVALID_PARAMS, "A prompt needs the signed-in person who sent it");
        }
        Actor actor = Actor.of(identity.subject(), identity.authorities());
        LOG.info("Prompt in {} from {} {}", context.getSessionId(), actor.login(), actor.authorities());
        Conversation conversation = conversation(context.getSessionId());
        // The CLI's prompt: a first line saying who sent it, then the message, with the prompt's _meta (its caller).
        List<ContentBlock> prompt = new ArrayList<>();
        prompt.add(new TextContent("From " + actor.login() + " " + actor.authorities() + ":"));
        prompt.addAll(request.prompt());
        PromptResponse response = conversation
            .forwarder()
            .forward(context, conversation.cli().client(), new PromptRequest(conversation.cli().sessionId(), prompt, request.meta()));
        LOG.info(
            "The agent CLI's turn in {} ended: {}{}",
            context.getSessionId(),
            response.stopReason().value(),
            context.isCancelled() ? ", stopped" : ""
        );
        if (StopReason.END_TURN.equals(response.stopReason()) && !context.isCancelled()) {
            newDraftPayable(conversation).ifPresent(amount ->
                askForApproval(new ClaimsMeta.Approval(conversation.claimNumber(), amount), context)
            );
        }
        // A stopped turn ends "cancelled", as ACP asks, even if the CLI had just finished or an approval was waiting.
        return context.isCancelled() ? PromptResponse.cancelled() : response;
    }

    @CloseSession
    public CloseSessionResponse closeSession(@SessionId String sessionId) {
        Conversation conversation = conversations.remove(sessionId);
        if (conversation != null) {
            conversation.cli().close();
            LOG.info("Agent CLI session {} stopped", sessionId);
        }
        return new CloseSessionResponse();
    }

    /** Stops every agent CLI still running, when the application stops. */
    @Override
    public void close() {
        conversations.keySet().forEach(this::closeSession);
    }

    /**
     * Runs with this class's class loader as the thread's context class loader. The SDK finds its JSON mapper through
     * the context class loader when the route layer starts the CLI's ACP client, and the threads the SDK runs in-process handlers on
     * do not carry the application's (on Quarkus they find none, or another class loader's).
     */
    private static <T> T withOwnClassLoader(Supplier<T> call) {
        Thread thread = Thread.currentThread();
        ClassLoader previous = thread.getContextClassLoader();
        thread.setContextClassLoader(ClaimsAgent.class.getClassLoader());
        try {
            return call.get();
        } finally {
            thread.setContextClassLoader(previous);
        }
    }

    private Conversation conversation(String sessionId) {
        Conversation conversation = conversations.get(sessionId);
        if (conversation == null) {
            throw new AcpProtocolException(AcpErrorCodes.RESOURCE_NOT_FOUND, "No conversation " + sessionId);
        }
        return conversation;
    }

    /**
     * The route request for the configured CLI and routes. With {@code claims-desk.agent.adapter-command} set, the CLI's
     * official adapter route runs that command instead of its own: a locally installed adapter, or in tests a fake
     * agent CLI.
     */
    private AcpRouteRequest.Builder request() {
        if (properties.adapterCommand().isEmpty()) {
            return routes.request();
        }
        AcpCli cli = AcpCli.named(routes.cli()).withCommand(AcpRoute.OFFICIAL_ADAPTER, properties.adapterCommand());
        return AcpRouteRequest.builder(cli)
            .routes(routes.routes().toArray(AcpRoute[]::new))
            .backend(new CodexAcpBackend(routes.codex()));
    }

    /** Passes the CLI's permission request up, never as an approval request: only this class asks those. */
    private static RequestPermissionResponse requestPermission(
        RequestPermissionRequest request,
        Function<RequestPermissionRequest, RequestPermissionResponse> forward
    ) {
        LOG.info("The agent CLI asks permission for {} ({})", request.toolCall().title(), request.toolCall().name());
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

    /** The draft's {@code Payable:} amount, once per draft: empty if there is no draft, no such line, or it was asked. */
    private static Optional<String> newDraftPayable(Conversation conversation) {
        Path file = conversation.workingDirectory().resolve(WorkingDirectory.DRAFT);
        String draft;
        try {
            draft = Files.isRegularFile(file) ? Files.readString(file) : null;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        if (draft == null || draft.equals(conversation.askedDraft().get())) {
            return Optional.empty();
        }
        Matcher payable = PAYABLE.matcher(draft);
        String amount = null;
        while (payable.find()) {
            amount = payable.group(1);
        }
        if (amount != null) {
            conversation.askedDraft().set(draft);
        }
        return Optional.ofNullable(amount);
    }

    /**
     * Asks the people in the conversation to approve the draft's amount (the SDK adds the turn's caller), and says in
     * the conversation what became of it. The answer only tells the agent the outcome and who answered: the
     * application has already recorded the decision, under the person who answered, before it answers "approve".
     */
    private static void askForApproval(ClaimsMeta.Approval approval, SyncPromptContext context) {
        String dollars = "$" + "%,.0f".formatted(new BigDecimal(approval.amount()));
        String title = "Approve " + dollars + " for " + approval.claimNumber() + "?";
        var description = new TextContent(
            "The decision draft proposes paying " + dollars + " on " + approval.claimNumber() + ". A person with the authority " +
                "approves it; the claims service checks their role and the amount, and records the decision under their login."
        );
        var toolCall = new ToolCallUpdate(
            "approval-" + UUID.randomUUID(),
            title,
            "Approve",
            ToolKind.OTHER,
            ToolCallStatus.PENDING,
            List.of(new ToolCallContentBlock("content", description)),
            null,
            Map.of("claimNumber", approval.claimNumber(), "amount", approval.amount()),
            null,
            null
        );
        List<PermissionOption> options = List.of(
            new PermissionOption(APPROVE, "Approve " + dollars, PermissionOptionKind.ALLOW_ONCE),
            new PermissionOption(DECLINE, "Decline", PermissionOptionKind.REJECT_ONCE)
        );
        LOG.info("Asking for approval of {} on {} in {}", dollars, approval.claimNumber(), context.getSessionId());
        String outcome;
        try {
            RequestPermissionResponse answer = context
                .client()
                .requestPermission(
                    new RequestPermissionRequest(context.getSessionId(), toolCall, options, ClaimsMeta.forApproval(approval))
                );
            outcome = context.isCancelled() && !(answer.outcome() instanceof PermissionSelected)
                ? "Stopped before anyone answered the approval request."
                : outcome(answer, dollars);
        } catch (RuntimeException e) {
            LOG.warn("The approval request in {} failed: {}", context.getSessionId(), e.getMessage());
            outcome = "No one answered the approval request.";
        }
        context.sendMessage("\n\n" + outcome);
    }

    private static String outcome(RequestPermissionResponse answer, String dollars) {
        if (!(answer.outcome() instanceof PermissionSelected selected)) {
            return "No one answered the approval request.";
        }
        String answeredBy = AcpCaller.fromMeta(answer.meta()).map(AcpCaller::id).orElse(null);
        if (answeredBy == null) {
            return "The approval was declined.";
        }
        String name = answeredBy.substring(0, 1).toUpperCase() + answeredBy.substring(1);
        return APPROVE.equals(selected.optionId())
            ? name + " approved " + dollars + ", and it's recorded on the claim."
            : name + " declined the approval; nothing is recorded.";
    }

    private String instructions(String claimNumber, String payableMaximum) {
        return """
        You assist insurance claims adjusters with claim %s. Each message starts with who sent it. The working \
        directory holds the policy wording (homeguard-policy-wording.md), the policy's schedule (%s: the \
        policyholder, the insured home, the period of cover, the deductible and the limit per peril) and the claim's \
        files: claim.md, the claim record and its evidence index, and one file per piece of evidence. Answer from \
        those files only, and never change them. Read them one file at a time, one file per command or tool call: \
        the desk refuses any request it cannot check. Cite the policy clauses you rely on by number, for example \
        "clause 2.1", and name the files you used. Say what is missing when the evidence does not settle a question. \
        Your answers are shown as Markdown: use short paragraphs, headings, bulleted lists and bold, and no tables. \
        When asked to draft the decision, write it to %s in the working directory, as one whole file, with your \
        file-writing tool rather than a shell command, and to no other file; writing asks the adjuster's permission. \
        To change the decision draft, replace it in one write; never delete it. End the draft with one line of its own, "Payable: " and \
        the amount you recommend paying in whole dollars, digits only, no $ sign or commas (for example \
        "Payable: 37500"). The claims service computes the most the policy pays on this claim: $%s, the amount \
        claimed less the deductible, within the limit for its peril. Propose that amount unless the evidence gives a \
        reason to pay less; if it does, say why in the draft. The service checks whatever amount the draft proposes. \
        A draft is not an approval: you never approve or decline a claim. Once the draft is \
        written, the desk asks a person to approve that amount. A person records the \
        decision, and an adjuster may approve at most $%s after the deductible; above that the supervisor approves. \
        People may also talk among themselves in the conversation; what they said since your last turn is given to \
        you at the start of your next one, as context.""".formatted(
            claimNumber,
            WorkingDirectory.SCHEDULE,
            WorkingDirectory.DRAFT,
            "%,.0f".formatted(new BigDecimal(payableMaximum)),
            "%,.0f".formatted(properties.adjusterLimit())
        );
    }
}
