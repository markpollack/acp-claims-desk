package com.example.claimsdesk.agent;

import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Settings for the agent and the agent CLI it drives ({@code claims-desk.agent.*}).
 *
 * @param command the agent CLI that speaks ACP over stdio, with its arguments
 * @param settingSources the Claude Code setting sources the adapter loads ({@code user}, {@code project},
 *        {@code local}); none by default, so the operator's own Claude Code settings do not apply
 * @param permissionMode the Claude Code permission mode each session is switched to after {@code session/new}
 *        ({@code default}: Claude Code asks before it edits or runs a command). Without it the adapter starts in
 *        {@code auto}, which approves on its own and asks nothing; see GAPS.md
 * @param workRoot where the conversations' working directories are made
 * @param domainDir the policy wording and the claims' files
 * @param startTimeout how long starting the CLI and opening its session may take
 * @param permissionAnswer how the application answers a permission request until the UI does (step 4):
 *        {@code reject} (the default) or {@code allow}
 */
@ConfigurationProperties("claims-desk.agent")
public record ClaimsAgentProperties(
    List<String> command,
    List<String> settingSources,
    String permissionMode,
    Path workRoot,
    Path domainDir,
    Duration startTimeout,
    String permissionAnswer
) {
    public ClaimsAgentProperties {
        settingSources = settingSources == null ? List.of() : List.copyOf(settingSources);
        permissionMode = permissionMode == null ? "default" : permissionMode;
        permissionAnswer = permissionAnswer == null ? "reject" : permissionAnswer;
    }
}
