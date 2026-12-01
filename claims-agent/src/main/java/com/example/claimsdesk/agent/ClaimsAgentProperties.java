package com.example.claimsdesk.agent;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

/**
 * Settings for the agent and the agent CLI it drives. A plain record: each application builds it from its own
 * configuration, under {@code claims-desk.agent.*}.
 *
 * @param command the agent CLI that speaks ACP over stdio, with its arguments
 * @param settingSources the Claude Code setting sources the adapter loads ({@code user}, {@code project},
 *        {@code local}); none by default, so the operator's own Claude Code settings do not apply
 * @param permissionMode the Claude Code permission mode each session is switched to after {@code session/new}
 *        ({@code default}: Claude Code asks before it edits or runs a command). Without it the adapter starts in
 *        {@code auto}, which approves on its own and asks nothing
 * @param workRoot where the conversations' working directories are made
 * @param domainDir the policy wording, the policy schedules and the claims' files
 * @param turnTimeout how long a request may take that waits on Claude Code or a person: the agent CLI's own requests
 *        (starting it included), the application's request that opens a conversation, and the agent's wait for the
 *        answer to a permission request (the SDK's user-response timeout)
 * @param permissionTimeout how long a permission request waits for a person before it is cancelled
 * @param adjusterLimit the most an adjuster may approve, after the deductible; the agent is told it, and the
 *        approval endpoint enforces it
 */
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
