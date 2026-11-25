package com.example.claimsdesk.core.domain;

import static com.example.claimsdesk.core.domain.ClaimTestSamples.*;
import static com.example.claimsdesk.core.domain.EvidenceTestSamples.*;
import static org.assertj.core.api.Assertions.assertThat;

import static com.example.claimsdesk.core.domain.EqualsVerifier.verifyEquals;
import org.junit.jupiter.api.Test;

class EvidenceTest {

    @Test
    void equalsVerifier() throws Exception {
        verifyEquals(Evidence.class);
        Evidence evidence1 = getEvidenceSample1();
        Evidence evidence2 = new Evidence();
        assertThat(evidence1).isNotEqualTo(evidence2);

        evidence2.setId(evidence1.getId());
        assertThat(evidence1).isEqualTo(evidence2);

        evidence2 = getEvidenceSample2();
        assertThat(evidence1).isNotEqualTo(evidence2);
    }

    @Test
    void claimTest() {
        Evidence evidence = getEvidenceRandomSampleGenerator();
        Claim claimBack = getClaimRandomSampleGenerator();

        evidence.setClaim(claimBack);
        assertThat(evidence.getClaim()).isEqualTo(claimBack);

        evidence.claim(null);
        assertThat(evidence.getClaim()).isNull();
    }
}
