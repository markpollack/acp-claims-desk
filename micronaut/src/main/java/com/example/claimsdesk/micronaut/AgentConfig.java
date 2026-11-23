package com.example.claimsdesk.micronaut;

import com.example.claimsdesk.agent.ClaimsAgentProperties;
import io.micronaut.context.annotation.ConfigurationProperties;
import io.micronaut.core.annotation.Nullable;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;

/** The agent's settings, {@code claims-desk.agent.*}, as Micronaut reads them; unset ones take the record's defaults. */
@ConfigurationProperties("claims-desk.agent")
record AgentConfig(
    List<String> command,
    @Nullable List<String> settingSources,
    @Nullable String permissionMode,
    String workRoot,
    String domainDir,
    @Nullable Duration turnTimeout,
    @Nullable Duration permissionTimeout,
    @Nullable BigDecimal adjusterLimit
) {
    ClaimsAgentProperties toProperties() {
        return new ClaimsAgentProperties(
            command,
            settingSources,
            permissionMode,
            Path.of(workRoot),
            Path.of(domainDir),
            turnTimeout,
            permissionTimeout,
            adjusterLimit
        );
    }
}
