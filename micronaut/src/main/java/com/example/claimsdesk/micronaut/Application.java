package com.example.claimsdesk.micronaut;

import io.micronaut.context.annotation.Import;
import io.micronaut.core.annotation.Introspected;
import io.micronaut.runtime.Micronaut;
import jakarta.persistence.Entity;

/**
 * The claims desk on Micronaut. Micronaut writes its build-time metadata for the shared code here, in this app's
 * package, not in the core and the agent (they are compiled without annotation processors): the bean definition of
 * the {@code @AcpAgent} class, which {@code acp-micronaut-processor} makes a singleton, and the index of the core's JPA
 * entities, for micronaut-hibernate-jpa's entity scan.
 */
@Import(packages = "com.example.claimsdesk.agent")
@Introspected(packages = "com.example.claimsdesk.core.domain", includedAnnotations = Entity.class)
public final class Application {

    private Application() {}

    public static void main(String[] args) {
        Micronaut.run(Application.class, args);
    }
}
