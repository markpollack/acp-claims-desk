package com.example.claimsdesk.core;

import java.util.function.Supplier;

/**
 * The core's transactions, which each application supplies from its own framework (Spring's {@code TransactionTemplate},
 * Quarkus's {@code QuarkusTransaction}, Micronaut's {@code TransactionOperations}). The core never relies on an
 * interceptor or an annotation: every service method that reads or writes the database says so here, and a call made
 * inside another transaction joins it.
 */
public interface Transactions {
    /** Runs the work in a read-write transaction, joining the current one if there is one. */
    <T> T write(Supplier<T> work);

    /** Runs the work in a read-only transaction, joining the current one if there is one. */
    <T> T read(Supplier<T> work);

    default void run(Runnable work) {
        write(() -> {
            work.run();
            return null;
        });
    }
}
