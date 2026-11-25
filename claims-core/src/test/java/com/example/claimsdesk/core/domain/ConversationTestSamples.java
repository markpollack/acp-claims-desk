package com.example.claimsdesk.core.domain;

import java.util.Random;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

public class ConversationTestSamples {

    private static final Random random = new Random();
    private static final AtomicLong longCount = new AtomicLong(random.nextInt() + 2L * Integer.MAX_VALUE);

    public static Conversation getConversationSample1() {
        return new Conversation().id(1L).acpSessionId("acpSessionId1").workingDirectory("workingDirectory1");
    }

    public static Conversation getConversationSample2() {
        return new Conversation().id(2L).acpSessionId("acpSessionId2").workingDirectory("workingDirectory2");
    }

    public static Conversation getConversationRandomSampleGenerator() {
        return new Conversation()
            .id(longCount.incrementAndGet())
            .acpSessionId(UUID.randomUUID().toString())
            .workingDirectory(UUID.randomUUID().toString());
    }
}
