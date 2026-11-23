package com.example.claimsdesk.agent;

import java.math.BigDecimal;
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
 * @param domainDir the policy wording, the policy schedules and the claims' files
 * @param turnTimeout how long one ACP request may take, a whole prompt turn included, with a person answering a
 *        permission request on the way
 * @param permissionTimeout how long a permission request waits for a person before it is cancelled
 * @param adjusterLimit the most an adjuster may approve, after the deductible; the agent is told it, and the
 *        approval endpoint enforces it
 */
@ConfigurationProperties("claims-desk.agent")
public record ClaimsAgentProperties(
    List<String> command,
    List<String> settingSources,
    String permissionMode,
    Path workRoot,
    Path domainDir,
    Duration turnTimeout,
    Duration permissionTimeout,
    BigDecimal adjusterLimit
) {
    public ClaimsAgentProperties {
        settingSources = settingSources == null ? List.of() : List.copyOf(settingSources);
        permissionMode = permissionMode == null ? "default" : permissionMode;
        turnTimeout = turnTimeout == null ? Duration.ofMinutes(15) : turnTimeout;
        permissionTimeout = permissionTimeout == null ? Duration.ofMinutes(10) : permissionTimeout;
        adjusterLimit = adjusterLimit == null ? new BigDecimal("10000") : adjusterLimit;
    }
}
