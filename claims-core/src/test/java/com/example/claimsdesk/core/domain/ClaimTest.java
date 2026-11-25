package com.example.claimsdesk.core.domain;

import static com.example.claimsdesk.core.domain.ClaimNoteTestSamples.*;
import static com.example.claimsdesk.core.domain.ClaimTestSamples.*;
import static com.example.claimsdesk.core.domain.ConversationTestSamples.*;
import static com.example.claimsdesk.core.domain.EvidenceTestSamples.*;
import static com.example.claimsdesk.core.domain.PolicyTestSamples.*;
import static org.assertj.core.api.Assertions.assertThat;

import static com.example.claimsdesk.core.domain.EqualsVerifier.verifyEquals;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class ClaimTest {

    @Test
    void equalsVerifier() throws Exception {
        verifyEquals(Claim.class);
        Claim claim1 = getClaimSample1();
        Claim claim2 = new Claim();
        assertThat(claim1).isNotEqualTo(claim2);

        claim2.setId(claim1.getId());
        assertThat(claim1).isEqualTo(claim2);

        claim2 = getClaimSample2();
        assertThat(claim1).isNotEqualTo(claim2);
    }

    @Test
    void evidenceTest() {
        Claim claim = getClaimRandomSampleGenerator();
        Evidence evidenceBack = getEvidenceRandomSampleGenerator();

        claim.addEvidence(evidenceBack);
        assertThat(claim.getEvidences()).containsOnly(evidenceBack);
        assertThat(evidenceBack.getClaim()).isEqualTo(claim);

        claim.removeEvidence(evidenceBack);
        assertThat(claim.getEvidences()).doesNotContain(evidenceBack);
        assertThat(evidenceBack.getClaim()).isNull();

        claim.evidences(new HashSet<>(Set.of(evidenceBack)));
        assertThat(claim.getEvidences()).containsOnly(evidenceBack);
        assertThat(evidenceBack.getClaim()).isEqualTo(claim);

        claim.setEvidences(new HashSet<>());
        assertThat(claim.getEvidences()).doesNotContain(evidenceBack);
        assertThat(evidenceBack.getClaim()).isNull();
    }

    @Test
    void noteTest() {
        Claim claim = getClaimRandomSampleGenerator();
        ClaimNote claimNoteBack = getClaimNoteRandomSampleGenerator();

        claim.addNote(claimNoteBack);
        assertThat(claim.getNotes()).containsOnly(claimNoteBack);
        assertThat(claimNoteBack.getClaim()).isEqualTo(claim);

        claim.removeNote(claimNoteBack);
        assertThat(claim.getNotes()).doesNotContain(claimNoteBack);
        assertThat(claimNoteBack.getClaim()).isNull();

        claim.notes(new HashSet<>(Set.of(claimNoteBack)));
        assertThat(claim.getNotes()).containsOnly(claimNoteBack);
        assertThat(claimNoteBack.getClaim()).isEqualTo(claim);

        claim.setNotes(new HashSet<>());
        assertThat(claim.getNotes()).doesNotContain(claimNoteBack);
        assertThat(claimNoteBack.getClaim()).isNull();
    }

    @Test
    void conversationTest() {
        Claim claim = getClaimRandomSampleGenerator();
        Conversation conversationBack = getConversationRandomSampleGenerator();

        claim.addConversation(conversationBack);
        assertThat(claim.getConversations()).containsOnly(conversationBack);
        assertThat(conversationBack.getClaim()).isEqualTo(claim);

        claim.removeConversation(conversationBack);
        assertThat(claim.getConversations()).doesNotContain(conversationBack);
        assertThat(conversationBack.getClaim()).isNull();

        claim.conversations(new HashSet<>(Set.of(conversationBack)));
        assertThat(claim.getConversations()).containsOnly(conversationBack);
        assertThat(conversationBack.getClaim()).isEqualTo(claim);

        claim.setConversations(new HashSet<>());
        assertThat(claim.getConversations()).doesNotContain(conversationBack);
        assertThat(conversationBack.getClaim()).isNull();
    }

    @Test
    void policyTest() {
        Claim claim = getClaimRandomSampleGenerator();
        Policy policyBack = getPolicyRandomSampleGenerator();

        claim.setPolicy(policyBack);
        assertThat(claim.getPolicy()).isEqualTo(policyBack);

        claim.policy(null);
        assertThat(claim.getPolicy()).isNull();
    }
}
