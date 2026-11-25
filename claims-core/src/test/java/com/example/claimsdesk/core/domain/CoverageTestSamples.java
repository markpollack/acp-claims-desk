package com.example.claimsdesk.core.domain;

import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;

public class CoverageTestSamples {

    private static final Random random = new Random();
    private static final AtomicLong longCount = new AtomicLong(random.nextInt() + 2L * Integer.MAX_VALUE);

    public static Coverage getCoverageSample1() {
        return new Coverage().id(1L);
    }

    public static Coverage getCoverageSample2() {
        return new Coverage().id(2L);
    }

    public static Coverage getCoverageRandomSampleGenerator() {
        return new Coverage().id(longCount.incrementAndGet());
    }
}
