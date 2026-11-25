package com.example.claimsdesk.core.domain;

import java.util.Random;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

public class PolicyHolderTestSamples {

    private static final Random random = new Random();
    private static final AtomicLong longCount = new AtomicLong(random.nextInt() + 2L * Integer.MAX_VALUE);

    public static PolicyHolder getPolicyHolderSample1() {
        return new PolicyHolder().id(1L).name("name1").email("email1").phone("phone1");
    }

    public static PolicyHolder getPolicyHolderSample2() {
        return new PolicyHolder().id(2L).name("name2").email("email2").phone("phone2");
    }

    public static PolicyHolder getPolicyHolderRandomSampleGenerator() {
        return new PolicyHolder()
            .id(longCount.incrementAndGet())
            .name(UUID.randomUUID().toString())
            .email(UUID.randomUUID().toString())
            .phone(UUID.randomUUID().toString());
    }
}
