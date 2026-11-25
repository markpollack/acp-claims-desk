package com.example.claimsdesk.core.domain;

import java.util.Random;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

public class ClaimNoteTestSamples {

    private static final Random random = new Random();
    private static final AtomicLong longCount = new AtomicLong(random.nextInt() + 2L * Integer.MAX_VALUE);

    public static ClaimNote getClaimNoteSample1() {
        return new ClaimNote().id(1L).author("author1");
    }

    public static ClaimNote getClaimNoteSample2() {
        return new ClaimNote().id(2L).author("author2");
    }

    public static ClaimNote getClaimNoteRandomSampleGenerator() {
        return new ClaimNote().id(longCount.incrementAndGet()).author(UUID.randomUUID().toString());
    }
}
