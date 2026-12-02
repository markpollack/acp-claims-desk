package com.example.claimsdesk.core.conversation;

import static org.assertj.core.api.Assertions.assertThat;

import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionOption;
import com.agentclientprotocol.sdk.spec.AcpSchema.PermissionOptionKind;
import com.agentclientprotocol.sdk.spec.AcpSchema.RequestPermissionRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.TextContent;
import com.agentclientprotocol.sdk.spec.AcpSchema.ToolCallContent;
import com.agentclientprotocol.sdk.spec.AcpSchema.ToolCallContentBlock;
import com.agentclientprotocol.sdk.spec.AcpSchema.ToolCallDiff;
import com.agentclientprotocol.sdk.spec.AcpSchema.ToolCallLocation;
import com.agentclientprotocol.sdk.spec.AcpSchema.ToolCallStatus;
import com.agentclientprotocol.sdk.spec.AcpSchema.ToolCallUpdate;
import com.agentclientprotocol.sdk.spec.AcpSchema.ToolKind;
import com.example.claimsdesk.agent.WorkingDirectory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What the server allows without a person, and which requests are the decision draft's write, whichever agent CLI asks:
 * the tool's name and raw input as Claude Code sends them, or an ACP diff.
 */
class PermissionDeskPolicyTest {

    @TempDir
    Path dir;

    @Test
    void readOnlyToolsInsideTheConversationsDirectoryAreAllowedWithoutAPerson() {
        assertThat(PermissionDesk.readsInside(request("Read", Map.of("file_path", dir.resolve("claim.md").toString())), dir)).isTrue();
        assertThat(PermissionDesk.readsInside(request("Read", Map.of("file_path", "claim.md")), dir)).isTrue();
        assertThat(PermissionDesk.readsInside(request("Glob", Map.of("pattern", "*.md")), dir)).isTrue();
        assertThat(PermissionDesk.readsInside(request("Grep", Map.of("pattern", "deductible", "path", dir.toString())), dir)).isTrue();
        assertThat(PermissionDesk.readsInside(request("LS", Map.of("path", dir.toString())), dir)).isTrue();
        assertThat(PermissionDesk.readsInside(request("TodoWrite", Map.of("todos", List.of())), dir)).as("no file").isTrue();
    }

    @Test
    void readingOutsideTheDirectoryAndEveryOtherToolIsNot() {
        assertThat(PermissionDesk.readsInside(request("Read", Map.of("file_path", "../outside.txt")), dir)).isFalse();
        assertThat(PermissionDesk.readsInside(request("Read", Map.of("file_path", "/etc/passwd")), dir)).isFalse();
        assertThat(PermissionDesk.readsInside(request("Read", Map.of("file_path", "~/.ssh/id_rsa")), dir)).isFalse();
        assertThat(PermissionDesk.readsInside(request("Glob", Map.of("pattern", "../**/*.md")), dir)).isFalse();
        assertThat(PermissionDesk.readsInside(request("Glob", Map.of("pattern", "/home/**")), dir)).isFalse();
        assertThat(PermissionDesk.readsInside(request("Grep", Map.of("pattern", "x", "path", "/")), dir)).isFalse();
        assertThat(PermissionDesk.readsInside(request("Bash", Map.of("command", "cat claim.md")), dir)).isFalse();
        assertThat(PermissionDesk.readsInside(request("shell", Map.of("command", "cat claim.md")), dir)).isFalse();
        assertThat(PermissionDesk.readsInside(request("Write", Map.of("file_path", "decision-draft.md", "content", "x")), dir)).isFalse();
        assertThat(PermissionDesk.readsInside(request(null, Map.of("file_path", "claim.md")), dir)).as("no tool named").isFalse();
    }

    @Test
    void theDraftsWriteIsClaudeCodesWriteOfTheDraftFileOnly() {
        Map<String, Object> write = Map.of("file_path", dir.resolve(WorkingDirectory.DRAFT).toString(), "content", "Draft.");
        assertThat(PermissionDesk.draftContent(request("Write", write), dir)).isEqualTo("Draft.");
        assertThat(PermissionDesk.draftContent(request("Write", Map.of("file_path", "claim.md", "content", "x")), dir)).isNull();
        assertThat(PermissionDesk.draftContent(request("Write", Map.of("file_path", "sub/decision-draft.md", "content", "x")), dir)).isNull();
    }

    @Test
    void theDraftsWriteIsAlsoAnAcpDiffThatCreatesTheDraftOrReplacesAllOfIt() throws Exception {
        Path draft = dir.resolve(WorkingDirectory.DRAFT);
        assertThat(PermissionDesk.draftContent(diff("apply_patch", diffOf(draft.toString(), null, "Draft.\n")), dir)).isEqualTo("Draft.\n");

        Files.writeString(draft, "Old draft.\n");
        assertThat(PermissionDesk.draftContent(diff("apply_patch", diffOf(draft.toString(), "Old draft.\n", "New.\n")), dir)).isEqualTo("New.\n");
        assertThat(PermissionDesk.draftContent(diff("apply_patch", diffOf(draft.toString(), "draft", "part")), dir))
            .as("part of the file: the request does not say what the file will hold")
            .isNull();
        assertThat(PermissionDesk.draftContent(diff("apply_patch", diffOf(draft.toString(), null, "Draft.\n")), dir))
            .as("creating a file that exists")
            .isNull();
        assertThat(PermissionDesk.draftContent(diff("apply_patch", diffOf(dir.resolve("claim.md").toString(), null, "x")), dir)).isNull();
        assertThat(
            PermissionDesk.draftContent(
                diff("apply_patch", diffOf(draft.toString(), "Old draft.\n", "New.\n"), diffOf(dir.resolve("claim.md").toString(), null, "x")),
                dir
            )
        )
            .as("another file in the same request")
            .isNull();
        assertThat(PermissionDesk.draftContent(diff("apply_patch", new ToolCallContentBlock("content", new TextContent("x"))), dir)).isNull();
    }

    @Test
    void codexsApplyPatchOfTheDraftIsTheDraftsWriteAndNothingElseIs() throws Exception {
        Path draft = dir.resolve(WorkingDirectory.DRAFT);
        String path = draft.toString();
        assertThat(PermissionDesk.draftContent(patch(path, null, "Draft.\nPayable: 100\n", path), dir))
            .as("add")
            .isEqualTo("Draft.\nPayable: 100\n");

        Files.writeString(draft, "Old draft.\n");
        assertThat(PermissionDesk.draftContent(patch(path, "Old draft.\n", "New draft.\n", path), dir)).as("update").isEqualTo("New draft.\n");
        assertThat(PermissionDesk.draftContent(patch(path, "Old draft.\n", "", path), dir)).as("delete").isNull();
        assertThat(PermissionDesk.draftContent(patch(path, "Old draft.\n", "New draft.\n", path, dir.resolve("elsewhere.md").toString()), dir))
            .as("a move")
            .isNull();
        assertThat(PermissionDesk.draftContent(patch(dir.resolve("claim.md").toString(), null, "x", dir.resolve("claim.md").toString()), dir))
            .as("another file")
            .isNull();
        assertThat(
            PermissionDesk.draftContent(
                permission(
                    new ToolCallUpdate(
                        "t1",
                        "apply_patch",
                        "apply_patch",
                        ToolKind.EDIT,
                        ToolCallStatus.PENDING,
                        List.of(new ToolCallContentBlock("content", new TextContent("--- a/decision-draft.md\n+++ b/decision-draft.md"))),
                        List.of(new ToolCallLocation(path, null)),
                        Map.of("changes", List.of(Map.of("path", path, "type", "update", "diff", "@@"))),
                        null,
                        null
                    )
                ),
                dir
            )
        )
            .as("a patch that does not apply to the file: shown as text, not as a diff")
            .isNull();
    }

    @Test
    void aWriteRequestThatNamesNoFileIsNotTheDraftsWrite() {
        assertThat(PermissionDesk.draftContent(request("apply_patch", null), dir)).isNull();
        assertThat(PermissionDesk.draftContent(request("shell", Map.of("command", "printf 'x' > decision-draft.md")), dir)).isNull();
    }

    @Test
    void aRefusedRequestIsLoggedByItsShapeNeverItsText() {
        String path = dir.resolve(WorkingDirectory.DRAFT).toString();
        String deleted = PermissionDesk.requestShape(patch(path, "Old draft.\n", "", path));
        assertThat(deleted)
            .isEqualTo(
                "tool apply_patch, title \"apply_patch\", raw input [changes], locations [" + path + "], content [diff of " + path +
                ", oldText 11 chars, newText 0 chars]"
            )
            .doesNotContain("Old draft");
        assertThat(PermissionDesk.requestShape(diff("apply_patch", diffOf(path, null, "Secret draft."))))
            .as("no old text is not empty old text")
            .contains("oldText null, newText 13 chars")
            .doesNotContain("Secret");
        assertThat(PermissionDesk.requestShape(diff("apply_patch", new ToolCallContentBlock("content", new TextContent("*** Begin Patch")))))
            .endsWith("raw input none, locations none, content [text]")
            .doesNotContain("Begin Patch");
        assertThat(PermissionDesk.requestShape(request("Write", Map.of("file_path", path, "content", "Draft text."))))
            .isEqualTo("tool Write, title \"Write\", raw input [content, file_path], locations none, content none")
            .doesNotContain("Draft text");
        assertThat(PermissionDesk.requestShape(request("shell", null))).isEqualTo(
            "tool shell, title \"shell\", raw input none, locations none, content none"
        );
    }

    /** Codex's apply_patch on Agent Client's Java adapter: one ACP diff per file, the paths as locations. */
    private static RequestPermissionRequest patch(String path, @Nullable String oldText, String newText, String... locations) {
        return permission(
            new ToolCallUpdate(
                "t1",
                "apply_patch",
                "apply_patch",
                ToolKind.EDIT,
                ToolCallStatus.PENDING,
                List.of(diffOf(path, oldText, newText)),
                java.util.Arrays.stream(locations).map(l -> new ToolCallLocation(l, null)).toList(),
                Map.of("changes", List.of(Map.of("path", path, "type", oldText == null ? "add" : "update", "diff", "@@"))),
                null,
                null
            )
        );
    }

    private static ToolCallDiff diffOf(String path, @Nullable String oldText, String newText) {
        return new ToolCallDiff("diff", path, oldText, newText, null);
    }

    private static RequestPermissionRequest request(@Nullable String tool, @Nullable Object rawInput) {
        return permission(new ToolCallUpdate("t1", String.valueOf(tool), tool, ToolKind.OTHER, ToolCallStatus.PENDING, null, null, rawInput, null, null));
    }

    private static RequestPermissionRequest diff(String tool, ToolCallContent... content) {
        return permission(new ToolCallUpdate("t1", tool, tool, ToolKind.EDIT, ToolCallStatus.PENDING, List.of(content), null, null, null, null));
    }

    private static RequestPermissionRequest permission(ToolCallUpdate toolCall) {
        return new RequestPermissionRequest(
            "s1",
            toolCall,
            List.of(
                new PermissionOption("allow", "Allow", PermissionOptionKind.ALLOW_ONCE),
                new PermissionOption("reject", "Reject", PermissionOptionKind.REJECT_ONCE)
            )
        );
    }
}
