package com.example.claimsdesk.agent;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

/**
 * Settings for the agent. A plain record: each application builds it from its own configuration, under
 * {@code claims-desk.agent.*}. Which agent CLI the agent opens, and by which route, is Agent Client's configuration,
 * {@code agent-client.acp.*}.
 *
 * @param adapterCommand a command that replaces the official ACP adapter's for the chosen CLI on that route: a locally
 *        installed adapter, or in tests a fake agent CLI that speaks ACP over stdio; empty for the adapter's own
 * @param workRoot where the conversations' working directories are made
 * @param domainDir the policy wording, the policy schedules and the claims' files
 * @param turnTimeout how long a request may take that waits on the agent CLI or a person: the agent CLI's own requests
 *        (starting it included), the application's request that opens a conversation, and the agent's wait for the
 *        answer to a permission request (the SDK's user-response timeout)
 * @param permissionTimeout how long a permission request waits for a person before it is cancelled
 * @param adjusterLimit the most an adjuster may approve, after the deductible; the agent is told it, and the
 *        approval endpoint enforces it
 */
public record ClaimsAgentProperties(
    List<String> adapterCommand,
    Path workRoot,
    Path domainDir,
    Duration turnTimeout,
    Duration permissionTimeout,
    BigDecimal adjusterLimit
) {
    public ClaimsAgentProperties {
        adapterCommand = adapterCommand == null ? List.of() : List.copyOf(adapterCommand);
        turnTimeout = turnTimeout == null ? Duration.ofMinutes(15) : turnTimeout;
        permissionTimeout = permissionTimeout == null ? Duration.ofMinutes(10) : permissionTimeout;
        adjusterLimit = adjusterLimit == null ? new BigDecimal("10000") : adjusterLimit;
    }
}
