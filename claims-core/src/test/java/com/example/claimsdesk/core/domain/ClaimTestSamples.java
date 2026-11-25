package com.example.claimsdesk.core.domain;

import java.util.Random;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

public class ClaimTestSamples {

    private static final Random random = new Random();
    private static final AtomicLong longCount = new AtomicLong(random.nextInt() + 2L * Integer.MAX_VALUE);

    public static Claim getClaimSample1() {
        return new Claim().id(1L).claimNumber("claimNumber1");
    }

    public static Claim getClaimSample2() {
        return new Claim().id(2L).claimNumber("claimNumber2");
    }

    public static Claim getClaimRandomSampleGenerator() {
        return new Claim().id(longCount.incrementAndGet()).claimNumber(UUID.randomUUID().toString());
    }
}
