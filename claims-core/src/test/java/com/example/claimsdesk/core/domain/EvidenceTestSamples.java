package com.example.claimsdesk.core.domain;

import java.util.Random;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

public class EvidenceTestSamples {

    private static final Random random = new Random();
    private static final AtomicLong longCount = new AtomicLong(random.nextInt() + 2L * Integer.MAX_VALUE);

    public static Evidence getEvidenceSample1() {
        return new Evidence().id(1L).fileName("fileName1").description("description1");
    }

    public static Evidence getEvidenceSample2() {
        return new Evidence().id(2L).fileName("fileName2").description("description2");
    }

    public static Evidence getEvidenceRandomSampleGenerator() {
        return new Evidence()
            .id(longCount.incrementAndGet())
            .fileName(UUID.randomUUID().toString())
            .description(UUID.randomUUID().toString());
    }
}
