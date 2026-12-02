package com.example.claimsdesk.core.conversation;

import com.agentclientprotocol.sdk.spec.AcpReply;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionCancelled;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionOption;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionOptionKind;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionSelected;
import com.agentclientprotocol.sdk.spec.AcpSchema.RequestPermissionRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.RequestPermissionResponse;
import com.agentclientprotocol.sdk.spec.AcpSchema.TextContent;
import com.agentclientprotocol.sdk.spec.AcpSchema.ToolCallContent;
import com.agentclientprotocol.sdk.spec.AcpSchema.ToolCallContentBlock;
import com.agentclientprotocol.sdk.spec.AcpSchema.ToolCallDiff;
import com.agentclientprotocol.sdk.spec.AcpSchema.ToolCallLocation;
import com.agentclientprotocol.sdk.spec.AcpSchema.ToolCallTerminal;
import com.example.claimsdesk.agent.Actor;
import com.example.claimsdesk.agent.ClaimsAgentProperties;
import com.example.claimsdesk.agent.ClaimsMeta;
import com.example.claimsdesk.agent.WorkingDirectory;
import com.example.claimsdesk.core.claims.ClaimAccess;
import com.example.claimsdesk.core.claims.ClaimDecisionService;
import com.example.claimsdesk.core.data.ClaimNoteRepository;
import com.example.claimsdesk.core.data.ClaimRepository;
import com.example.claimsdesk.core.domain.ClaimNote;
import com.example.claimsdesk.core.domain.enumeration.NoteKind;
import com.example.claimsdesk.core.error.ForbiddenException;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The agent's permission requests, each its own decision by one person in the conversation.
 *
 * <p>The server decides first. Two kinds of request can be answered; anything else is refused before anyone is asked,
 * whatever they would have clicked:
 *
 * <ul>
 * <li>{@code write}: the agent CLI writing the conversation's decision draft ({@link WorkingDirectory#DRAFT}), as one
 * whole file, with the content it will write named in the request: Claude Code's {@code Write} (raw input
 * {@code file_path} and {@code content}), or a tool call whose only content is an ACP diff of that file. It is shown
 * with the server's own title, "Write decision-draft.md", whatever the CLI called it. The first answer from someone
 * who may see the claim decides it.
 * <li>{@code approval}: the agent class asks a person to approve an amount on the conversation's claim
 * ({@link ClaimsMeta#APPROVAL}). The amount is a proposal. The server works out who may answer from the amount (a
 * supervisor above the adjuster's limit, else an adjuster) and refuses anyone else. An "approve" is recorded through
 * {@link ClaimDecisionService#approve}, under the answering person's own login, which checks their authority, the
 * claim's state and the payable maximum. Only once the decision is committed does the agent hear the answer. If the
 * service refuses, the request stays pending and the agent hears nothing.
 * </ul>
 *
 * <p>Reading is not asked of people. An agent CLI that asks before every tool, as Claude Code does on Agent Client's Java
 * adapter, has its read-only tools ({@code Read}, {@code Glob}, {@code Grep}, {@code LS}) allowed by the server when
 * everything they name is inside the conversation's directory, and refused otherwise; and its task list
 * ({@code TodoWrite}, which touches no file) allowed. That is what Claude Code allows without asking in its default
 * mode, on the other routes. Nothing else is allowed without a person.
 *
 * <p>Waiting for a person touches no database: the conversation's claim and adjuster are kept from when it opened.
 * The only writes are in {@link #answer}, called from the application's endpoint inside its transaction; what the
 * answer tells the conversation, the people and the agent is handed back to run after that transaction commits.
 *
 * <p>Each pending request is shown in the conversation with "Yes, once" and "No", never an "always" option, and on the
 * personal stream of each person who may answer it ({@link PersonEvents}). A second answer, or an answer for another
 * conversation, is refused. The answer goes back as the SDK's {@link AcpReply}, completed in the answering person's
 * own request, so the agent hears who answered (their {@code AcpCaller}) apart from whose turn asked. A request nobody
 * answers within {@code claims-desk.agent.permission-timeout} is shown as expired and answered "cancelled". A request
 * still waiting when its turn is stopped ({@link ChatService#cancel}), or when the agent stops waiting for it, is shown
 * as cancelled and answered "cancelled", as ACP asks of a cancelled turn.
 */
public class PermissionDesk {

    private static final Logger LOG = LoggerFactory.getLogger(PermissionDesk.class);

    public static final String WRITE = "write";
    public static final String APPROVAL = "approval";
    public static final String SUPERVISOR = "supervisor";
    public static final String ADJUSTER = "adjuster";

    /**
     * A request waiting for a person: what it asks (for a write, the content it would write; for an approval, the
     * amount and the role that may answer), the two options offered, and when it was asked.
     */
    record Pending(
        String id,
        Long claimId,
        String claimNumber,
        @Nullable String assignedAdjuster,
        String sessionId,
        String kind,
        String title,
        @Nullable String content,
        @Nullable BigDecimal amount,
        @Nullable String requiredRole,
        String allowOnce,
        String rejectOnce,
        Instant at,
        AcpReply<RequestPermissionResponse> reply
    ) {
        Asked asked() {
            return new Asked(id, claimId, claimNumber, kind, title, amount == null ? null : amount.toPlainString(), requiredRole, at);
        }
    }

    /** A pending request as the home page and the personal stream show it. Read only; it answers nothing. */
    public record Asked(
        String requestId,
        Long claimId,
        String claimNumber,
        String kind,
        String title,
        @Nullable String amount,
        @Nullable String requiredRole,
        Instant at
    ) {
        /** Whether the actor holds the role the request needs; seeing the claim is checked separately. */
        public boolean roleAllows(Actor actor) {
            if (SUPERVISOR.equals(requiredRole)) {
                return actor.isSupervisor();
            }
            if (ADJUSTER.equals(requiredRole)) {
                return actor.isAdjuster() || actor.isSupervisor();
            }
            return true;
        }
    }

    /** The open conversations, by ACP session: their claim, its adjuster and the working directory. */
    private record Conversation(Long claimId, String claimNumber, @Nullable String assignedAdjuster, Path workingDirectory) {}

    private final ChatEvents events;
    private final PersonEvents personEvents;
    private final ClaimDecisionService decisions;
    private final ClaimRepository claimRepository;
    private final ClaimNoteRepository claimNoteRepository;
    private final ClaimsAgentProperties properties;
    private final Map<String, Conversation> conversations = new ConcurrentHashMap<>();
    private final Map<String, Pending> pending = new ConcurrentHashMap<>();

    public PermissionDesk(
        ChatEvents events,
        PersonEvents personEvents,
        ClaimDecisionService decisions,
        ClaimRepository claimRepository,
        ClaimNoteRepository claimNoteRepository,
        ClaimsAgentProperties properties
    ) {
        this.events = events;
        this.personEvents = personEvents;
        this.decisions = decisions;
        this.claimRepository = claimRepository;
        this.claimNoteRepository = claimNoteRepository;
        this.properties = properties;
    }

    void opened(String sessionId, Long claimId, String claimNumber, @Nullable String assignedAdjuster, Path workingDirectory) {
        conversations.put(sessionId, new Conversation(claimId, claimNumber, assignedAdjuster, workingDirectory));
    }

    /**
     * Whether the actor may act on the conversation's ACP session: it is open and they may see its claim. Reads only
     * memory, for the SDK's session check.
     */
    public boolean maySee(String sessionId, Actor actor) {
        Conversation conversation = conversations.get(sessionId);
        return conversation != null && ClaimAccess.canSee(conversation.assignedAdjuster(), actor);
    }

    /** The conversation's session is closed: nobody may act on it any more. */
    void forget(String sessionId) {
        conversations.remove(sessionId);
    }

    /** The conversation is ending: its requests still waiting end too, unanswered. */
    void closed(String sessionId) {
        pending
            .values()
            .stream()
            .filter(p -> p.sessionId().equals(sessionId))
            .forEach(p -> {
                synchronized (p) {
                    if (pending.remove(p.id(), p)) {
                        personEvents.settled(p.id());
                        p.reply().complete(cancelled(), null);
                    }
                }
            });
    }

    /** The conversation's turn is being stopped: its requests still waiting are shown cancelled and answered "cancelled". */
    void cancelled(String sessionId) {
        pending
            .values()
            .stream()
            .filter(p -> p.sessionId().equals(sessionId))
            .forEach(this::cancel);
    }

    /** Called by the in-process ACP client when the agent asks permission; waits until a person answers. */
    public RequestPermissionResponse ask(RequestPermissionRequest request) {
        String sessionId = request.sessionId();
        Conversation conversation = conversations.get(sessionId);
        String allowOnce = optionId(request, PermissionOptionKind.ALLOW_ONCE);
        String rejectOnce = optionId(request, PermissionOptionKind.REJECT_ONCE);
        ClaimsMeta.Approval approval = ClaimsMeta.approval(request.meta());
        if (approval != null) {
            return askApproval(request, approval, conversation, allowOnce, rejectOnce);
        }
        String title = String.valueOf(request.toolCall().title());
        if (conversation != null && allowOnce != null && readsInside(request, conversation.workingDirectory())) {
            LOG.info("Permission allowed by the server in {}: {} {}", sessionId, request.toolCall().name(), request.toolCall().rawInput());
            return answer(allowOnce);
        }
        String content = conversation == null ? null : draftContent(request, conversation.workingDirectory());
        if (content == null || allowOnce == null || rejectOnce == null) {
            return refused(request, title, WRITE, null, rejectOnce);
        }
        Pending asked = new Pending(
            UUID.randomUUID().toString(),
            conversation.claimId(),
            conversation.claimNumber(),
            conversation.assignedAdjuster(),
            sessionId,
            WRITE,
            "Write " + WorkingDirectory.DRAFT,
            content,
            null,
            null,
            allowOnce,
            rejectOnce,
            Instant.now(),
            AcpReply.create()
        );
        return await(asked);
    }

    /**
     * The agent asks a person to approve an amount. The server checks it is this conversation's claim and a whole
     * amount, and decides who may answer from the amount; the title shown is the server's own. The amount is checked
     * again, against the payable maximum, when someone approves.
     */
    private RequestPermissionResponse askApproval(
        RequestPermissionRequest request,
        ClaimsMeta.Approval approval,
        @Nullable Conversation conversation,
        @Nullable String allowOnce,
        @Nullable String rejectOnce
    ) {
        String sessionId = request.sessionId();
        if (
            conversation == null ||
            !conversation.claimNumber().equals(approval.claimNumber()) ||
            !approval.amount().matches("\\d{1,12}") ||
            allowOnce == null ||
            rejectOnce == null
        ) {
            return refused(request, String.valueOf(request.toolCall().title()), APPROVAL, null, rejectOnce);
        }
        BigDecimal amount = new BigDecimal(approval.amount());
        String requiredRole = amount.compareTo(properties.adjusterLimit()) > 0 ? SUPERVISOR : ADJUSTER;
        Pending asked = new Pending(
            UUID.randomUUID().toString(),
            conversation.claimId(),
            conversation.claimNumber(),
            conversation.assignedAdjuster(),
            sessionId,
            APPROVAL,
            "Approve $" + "%,.0f".formatted(amount) + " for " + conversation.claimNumber() + "?",
            description(request),
            amount,
            requiredRole,
            allowOnce,
            rejectOnce,
            Instant.now(),
            AcpReply.create()
        );
        return await(asked);
    }

    /**
     * Shows the request as pending to everyone in the conversation and to each person who may answer it, and waits for
     * someone's answer, or the permission timeout.
     */
    private RequestPermissionResponse await(Pending asked) {
        pending.put(asked.id(), asked);
        events.permission(asked.sessionId(), permission(asked, asked.title(), asked.content(), "pending", null));
        personEvents.needsYou(needsYou(asked.asked()), actor -> mayAnswer(asked, actor));
        after(properties.permissionTimeout()).execute(() -> expire(asked));
        try {
            return asked.reply().await();
        } catch (CancellationException e) {
            // The turn was stopped, or the agent stopped waiting: the request ends cancelled.
            cancel(asked);
            return cancelled();
        } finally {
            if (pending.remove(asked.id(), asked)) {
                personEvents.settled(asked.id());
            }
        }
    }

    /**
     * Nobody answered in time: the request is shown as expired and answered "cancelled". If someone answered just now,
     * their answer reaches the agent once the decision is committed, or the request is cancelled a minute later.
     */
    private void expire(Pending asked) {
        synchronized (asked) {
            if (pending.remove(asked.id(), asked)) {
                events.permission(asked.sessionId(), permission(asked, asked.title(), null, "expired", null));
                personEvents.settled(asked.id());
                asked.reply().complete(cancelled(), null);
                return;
            }
        }
        after(Duration.ofMinutes(1)).execute(() -> asked.reply().complete(cancelled(), null));
    }

    /**
     * Shows the request cancelled and answers it "cancelled", if it is still waiting; an answer someone gave just now
     * still reaches the agent once it is committed.
     */
    private void cancel(Pending asked) {
        synchronized (asked) {
            if (pending.remove(asked.id(), asked)) {
                events.permission(asked.sessionId(), permission(asked, asked.title(), null, "cancelled", null));
                personEvents.settled(asked.id());
                asked.reply().complete(cancelled(), null);
            }
        }
    }

    private static Executor after(Duration delay) {
        return CompletableFuture.delayedExecutor(delay.toMillis(), TimeUnit.MILLISECONDS);
    }

    private static RequestPermissionResponse cancelled() {
        return new RequestPermissionResponse(new PermissionCancelled());
    }

    /** Whether the actor may answer the request: they may see its claim and hold the role it needs. */
    private static boolean mayAnswer(Pending request, Actor actor) {
        return ClaimAccess.canSee(request.assignedAdjuster(), actor) && request.asked().roleAllows(actor);
    }

    /**
     * One person's answer to one pending request of the claim's conversation. The caller has already checked that the
     * person may see the claim. For an approval the person must hold the required role, and an "approve" is recorded
     * through {@link ClaimDecisionService#approve} under their own login; if either check refuses, the request stays
     * pending. An allowed draft write adds the draft the person allowed to the claim's timeline: a note, not an
     * approval. These are the answer's database writes, made in the caller's transaction.
     *
     * @return what to tell everyone once the caller's transaction has committed: the conversation and the people see
     *     the answer (and the note it recorded), and the agent hears it, answered by the signed-in person of the
     *     request that runs it
     * @throws ForbiddenException if the person may not answer this approval, or the service refuses their authority
     * @throws IllegalArgumentException if the service refuses the amount or the claim's state
     */
    Runnable answer(Long claimId, String requestId, boolean allow, Actor actor) {
        Pending request = pending.get(requestId);
        if (request == null || !request.claimId().equals(claimId)) {
            throw new StaleAnswerException();
        }
        if (!request.asked().roleAllows(actor)) {
            throw new ForbiddenException("Only a " + request.requiredRole() + " can answer this approval");
        }
        synchronized (request) {
            if (pending.get(requestId) != request) {
                throw new StaleAnswerException();
            }
            ClaimNote recorded = null;
            if (allow && APPROVAL.equals(request.kind())) {
                recorded = decisions.approve(claimId, request.amount(), actor).note();
            } else if (allow && WRITE.equals(request.kind())) {
                recorded = recordDraft(request, actor);
            }
            pending.remove(requestId, request);
            ChatEvents.Note note = recorded == null
                ? null
                : new ChatEvents.Note(recorded.getId(), recorded.getKind().name(), recorded.getAuthor());
            return () -> {
                if (note != null && APPROVAL.equals(request.kind())) {
                    events.note(request.sessionId(), note);
                }
                events.permission(request.sessionId(), permission(request, null, null, allow ? "allowed" : "rejected", actor.login()));
                if (note != null && WRITE.equals(request.kind())) {
                    events.note(request.sessionId(), note);
                }
                personEvents.settled(requestId);
                request.reply().complete(answer(allow ? request.allowOnce() : request.rejectOnce()));
            };
        }
    }

    /** Adds the decision draft the person allowed to the claim's timeline, as the agent's summary. */
    private ClaimNote recordDraft(Pending request, Actor actor) {
        return claimNoteRepository.add(
            new ClaimNote()
                .claim(claimRepository.getReference(request.claimId()))
                .kind(NoteKind.AGENT_SUMMARY)
                .author("agent, write allowed by " + actor.login())
                .body(request.content())
                .createdAt(Instant.now())
        );
    }

    /** The pending requests this person may answer: they may see the claim and hold the role it needs. */
    public List<PersonEvents.NeedsYou> needsYou(Actor actor) {
        return pending
            .values()
            .stream()
            .filter(request -> mayAnswer(request, actor))
            .map(Pending::asked)
            .sorted(Comparator.comparing(Asked::at))
            .map(PermissionDesk::needsYou)
            .toList();
    }

    /** The pending requests on the claims this person may see, oldest first, and whether they may answer each. */
    List<WaitingList.Waiting> waiting(Actor actor) {
        return pending
            .values()
            .stream()
            .filter(request -> ClaimAccess.canSee(request.assignedAdjuster(), actor))
            .sorted(Comparator.comparing(Pending::at))
            .map(request -> {
                Asked asked = request.asked();
                return new WaitingList.Waiting(
                    asked.claimId(),
                    asked.claimNumber(),
                    asked.requestId(),
                    asked.kind(),
                    asked.amount(),
                    asked.requiredRole(),
                    asked.roleAllows(actor)
                );
            })
            .toList();
    }

    /**
     * Refused by the server before anyone is asked: the agent gets "reject", from nobody. The log says what the request
     * carried ({@link #requestShape}), so a refusal can be explained without the content it would have written.
     */
    private RequestPermissionResponse refused(
        RequestPermissionRequest request,
        String title,
        String kind,
        @Nullable String amount,
        @Nullable String rejectOnce
    ) {
        String sessionId = request.sessionId();
        LOG.info("Permission refused by the server in {}: {}; {}", sessionId, title, requestShape(request));
        events.permission(sessionId, new ChatEvents.Permission(null, title, null, "refused", "server", kind, amount, null));
        return answer(rejectOnce);
    }

    private static ChatEvents.Permission permission(
        Pending request,
        @Nullable String title,
        @Nullable String content,
        String status,
        @Nullable String by
    ) {
        return new ChatEvents.Permission(
            request.id(),
            title,
            content,
            status,
            by,
            request.kind(),
            request.amount() == null ? null : request.amount().toPlainString(),
            request.requiredRole()
        );
    }

    private static PersonEvents.NeedsYou needsYou(Asked asked) {
        return new PersonEvents.NeedsYou(
            asked.at(),
            asked.claimId(),
            asked.claimNumber(),
            asked.requestId(),
            asked.title(),
            asked.amount(),
            asked.kind()
        );
    }

    /**
     * The content to write, if the request writes the draft file in the conversation's directory as one whole file:
     * Claude Code's {@code Write} (raw input {@code file_path} and {@code content}, nothing else), or a tool call whose
     * only content is one ACP diff of that file that creates it, or replaces what it holds now (the diff's old text is
     * the file as it is), with content, and whose locations, if any, name that file only (no move, no other file).
     */
    static @Nullable String draftContent(RequestPermissionRequest request, Path workingDirectory) {
        Path draft = workingDirectory.resolve(WorkingDirectory.DRAFT).normalize();
        if (
            request.toolCall().rawInput() instanceof Map<?, ?> input &&
            input.size() == 2 &&
            input.get("file_path") instanceof String path &&
            input.get("content") instanceof String content &&
            workingDirectory.resolve(path).normalize().equals(draft)
        ) {
            return content;
        }
        List<ToolCallContent> blocks = request.toolCall().content();
        List<ToolCallLocation> locations = request.toolCall().locations();
        if (
            blocks != null &&
            blocks.size() == 1 &&
            blocks.getFirst() instanceof ToolCallDiff diff &&
            diff.path() != null &&
            diff.newText() != null &&
            !diff.newText().isBlank() &&
            workingDirectory.resolve(diff.path()).normalize().equals(draft) &&
            (locations == null ||
                locations.stream().allMatch(l -> l.path() != null && workingDirectory.resolve(l.path()).normalize().equals(draft))) &&
            (diff.oldText() == null ? !Files.exists(draft) : diff.oldText().equals(currentText(draft)))
        ) {
            return diff.newText();
        }
        return null;
    }

    /**
     * What a permission request carries, for the log, never the text itself: the tool's name and title, the names of its
     * raw input's fields, its locations, and the kind of each piece of its tool-call content ({@code diff}, {@code text},
     * {@code terminal}, ...; {@code none} if it has none), with each diff's path and the length of its old and new text
     * ({@code null} when absent, apart from empty).
     */
    static String requestShape(RequestPermissionRequest request) {
        var toolCall = request.toolCall();
        String rawInput = toolCall.rawInput() instanceof Map<?, ?> input
            ? input.keySet().stream().map(String::valueOf).sorted().toList().toString()
            : toolCall.rawInput() == null ? "none" : toolCall.rawInput().getClass().getSimpleName();
        String locations = toolCall.locations() == null || toolCall.locations().isEmpty()
            ? "none"
            : toolCall.locations().stream().map(l -> String.valueOf(l.path())).toList().toString();
        String content = toolCall.content() == null || toolCall.content().isEmpty()
            ? "none"
            : toolCall.content().stream().map(PermissionDesk::contentShape).toList().toString();
        return "tool %s, title \"%s\", raw input %s, locations %s, content %s".formatted(
            toolCall.name(),
            toolCall.title(),
            rawInput,
            locations,
            content
        );
    }

    private static String contentShape(ToolCallContent content) {
        if (content instanceof ToolCallDiff diff) {
            return "diff of %s, oldText %s, newText %s".formatted(diff.path(), length(diff.oldText()), length(diff.newText()));
        }
        if (content instanceof ToolCallContentBlock block) {
            return block.content() instanceof TextContent
                ? "text"
                : block.content() == null ? "content none" : "content " + block.content().getClass().getSimpleName();
        }
        if (content instanceof ToolCallTerminal) {
            return "terminal";
        }
        return content == null ? "null" : content.getClass().getSimpleName();
    }

    private static String length(@Nullable String text) {
        return text == null ? "null" : text.length() + " chars";
    }

    /** Claude Code's read-only tools, and the paths in their raw input that must be inside the directory. */
    private static final Map<String, List<String>> READ_ONLY_TOOLS = Map.of(
        "Read",
        List.of("file_path"),
        "LS",
        List.of("path"),
        "Glob",
        List.of("path", "pattern"),
        "Grep",
        List.of("path", "glob")
    );

    /**
     * Whether the request only reads inside the conversation's directory, or keeps the agent's task list: a read-only
     * tool whose every path (a missing one means the directory) is inside it, or {@code TodoWrite}.
     */
    static boolean readsInside(RequestPermissionRequest request, Path workingDirectory) {
        String tool = request.toolCall().name();
        if ("TodoWrite".equals(tool)) {
            return true;
        }
        List<String> keys = tool == null ? null : READ_ONLY_TOOLS.get(tool);
        if (keys == null || !(request.toolCall().rawInput() instanceof Map<?, ?> input)) {
            return false;
        }
        Path directory = workingDirectory.toAbsolutePath().normalize();
        for (String key : keys) {
            Object value = input.get(key);
            if (value == null) {
                continue;
            }
            if (!(value instanceof String path) || path.contains("..") || path.startsWith("~")) {
                return false;
            }
            if (!directory.resolve(path).normalize().startsWith(directory)) {
                return false;
            }
        }
        return true;
    }

    private static @Nullable String currentText(Path file) {
        try {
            return Files.isRegularFile(file) ? Files.readString(file) : null;
        } catch (IOException e) {
            return null;
        }
    }

    /** The request's description, as text: shown to people, never read by a check. */
    private static @Nullable String description(RequestPermissionRequest request) {
        if (request.toolCall().content() == null) {
            return null;
        }
        return request
            .toolCall()
            .content()
            .stream()
            .filter(ToolCallContentBlock.class::isInstance)
            .map(c -> ((ToolCallContentBlock) c).content())
            .filter(TextContent.class::isInstance)
            .map(c -> ((TextContent) c).text())
            .findFirst()
            .orElse(null);
    }

    private static @Nullable String optionId(RequestPermissionRequest request, PermissionOptionKind kind) {
        return request
            .options()
            .stream()
            .filter(o -> kind.equals(o.kind()))
            .map(PermissionOption::optionId)
            .findFirst()
            .orElse(null);
    }

    private static RequestPermissionResponse answer(@Nullable String optionId) {
        return optionId == null ? cancelled() : new RequestPermissionResponse(new PermissionSelected(optionId));
    }

    public static class StaleAnswerException extends RuntimeException {

        StaleAnswerException() {
            super("That permission request is no longer waiting for an answer");
        }
    }
}
