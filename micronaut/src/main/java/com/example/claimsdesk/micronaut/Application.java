package com.example.claimsdesk.micronaut;

import io.micronaut.core.annotation.Introspected;
import io.micronaut.runtime.Micronaut;
import jakarta.persistence.Entity;

/**
 * The claims desk on Micronaut. The build-time index of the core's JPA entities, for micronaut-hibernate-jpa's
 * entity scan, is generated here, in this app's package, not in the core.
 */
@Introspected(packages = "com.example.claimsdesk.core.domain", includedAnnotations = Entity.class)
public final class Application {

    private Application() {}

    public static void main(String[] args) {
        Micronaut.run(Application.class, args);
    }
}
