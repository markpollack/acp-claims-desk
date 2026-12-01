package com.example.claimsdesk.quarkus;

import com.example.claimsdesk.agent.ClaimsAgentProperties;
import io.smallrye.config.ConfigMapping;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

/** The agent's settings, {@code claims-desk.agent.*}, as Quarkus reads them; unset ones take the record's defaults. */
@ConfigMapping(prefix = "claims-desk.agent")
interface AgentConfig {
    Optional<List<String>> adapterCommand();

    String workRoot();

    String domainDir();

    Optional<Duration> turnTimeout();

    Optional<Duration> permissionTimeout();

    Optional<BigDecimal> adjusterLimit();

    default ClaimsAgentProperties toProperties() {
        return new ClaimsAgentProperties(
            adapterCommand().orElse(null),
            Path.of(workRoot()),
            Path.of(domainDir()),
            turnTimeout().orElse(null),
            permissionTimeout().orElse(null),
            adjusterLimit().orElse(null)
        );
    }
}
