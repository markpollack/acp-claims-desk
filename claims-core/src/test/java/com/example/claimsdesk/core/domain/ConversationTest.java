package com.example.claimsdesk.core.domain;

import static com.example.claimsdesk.core.domain.ClaimTestSamples.*;
import static com.example.claimsdesk.core.domain.ConversationTestSamples.*;
import static org.assertj.core.api.Assertions.assertThat;

import static com.example.claimsdesk.core.domain.EqualsVerifier.verifyEquals;
import org.junit.jupiter.api.Test;

class ConversationTest {

    @Test
    void equalsVerifier() throws Exception {
        verifyEquals(Conversation.class);
        Conversation conversation1 = getConversationSample1();
        Conversation conversation2 = new Conversation();
        assertThat(conversation1).isNotEqualTo(conversation2);

        conversation2.setId(conversation1.getId());
        assertThat(conversation1).isEqualTo(conversation2);

        conversation2 = getConversationSample2();
        assertThat(conversation1).isNotEqualTo(conversation2);
    }

    @Test
    void claimTest() {
        Conversation conversation = getConversationRandomSampleGenerator();
        Claim claimBack = getClaimRandomSampleGenerator();

        conversation.setClaim(claimBack);
        assertThat(conversation.getClaim()).isEqualTo(claimBack);

        conversation.claim(null);
        assertThat(conversation.getClaim()).isNull();
    }
}
