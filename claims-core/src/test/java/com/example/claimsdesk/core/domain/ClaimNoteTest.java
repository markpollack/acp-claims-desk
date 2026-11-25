package com.example.claimsdesk.core.domain;

import static com.example.claimsdesk.core.domain.ClaimNoteTestSamples.*;
import static com.example.claimsdesk.core.domain.ClaimTestSamples.*;
import static org.assertj.core.api.Assertions.assertThat;

import static com.example.claimsdesk.core.domain.EqualsVerifier.verifyEquals;
import org.junit.jupiter.api.Test;

class ClaimNoteTest {

    @Test
    void equalsVerifier() throws Exception {
        verifyEquals(ClaimNote.class);
        ClaimNote claimNote1 = getClaimNoteSample1();
        ClaimNote claimNote2 = new ClaimNote();
        assertThat(claimNote1).isNotEqualTo(claimNote2);

        claimNote2.setId(claimNote1.getId());
        assertThat(claimNote1).isEqualTo(claimNote2);

        claimNote2 = getClaimNoteSample2();
        assertThat(claimNote1).isNotEqualTo(claimNote2);
    }

    @Test
    void claimTest() {
        ClaimNote claimNote = getClaimNoteRandomSampleGenerator();
        Claim claimBack = getClaimRandomSampleGenerator();

        claimNote.setClaim(claimBack);
        assertThat(claimNote.getClaim()).isEqualTo(claimBack);

        claimNote.claim(null);
        assertThat(claimNote.getClaim()).isNull();
    }
}
