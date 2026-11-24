package com.example.claimsdesk.config;

import com.example.claimsdesk.agent.ClaimsAgentProperties;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/** The agent's settings, {@code claims-desk.agent.*}, as Spring Boot reads them; unset ones take the record's defaults. */
@ConfigurationProperties("claims-desk.agent")
record AgentConfig(
    List<String> command,
    List<String> settingSources,
    String permissionMode,
    String workRoot,
    String domainDir,
    Duration turnTimeout,
    Duration permissionTimeout,
    BigDecimal adjusterLimit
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
