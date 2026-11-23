package com.example.claimsdesk.micronaut;

import io.micronaut.runtime.Micronaut;

/** The claims desk's agent on Micronaut. */
public final class Application {

    private Application() {}

    public static void main(String[] args) {
        Micronaut.run(Application.class, args);
    }
}
