package com.example.claimsdesk.core.domain;

import static com.example.claimsdesk.core.domain.CoverageTestSamples.*;
import static com.example.claimsdesk.core.domain.PolicyTestSamples.*;
import static org.assertj.core.api.Assertions.assertThat;

import static com.example.claimsdesk.core.domain.EqualsVerifier.verifyEquals;
import org.junit.jupiter.api.Test;

class CoverageTest {

    @Test
    void equalsVerifier() throws Exception {
        verifyEquals(Coverage.class);
        Coverage coverage1 = getCoverageSample1();
        Coverage coverage2 = new Coverage();
        assertThat(coverage1).isNotEqualTo(coverage2);

        coverage2.setId(coverage1.getId());
        assertThat(coverage1).isEqualTo(coverage2);

        coverage2 = getCoverageSample2();
        assertThat(coverage1).isNotEqualTo(coverage2);
    }

    @Test
    void policyTest() {
        Coverage coverage = getCoverageRandomSampleGenerator();
        Policy policyBack = getPolicyRandomSampleGenerator();

        coverage.setPolicy(policyBack);
        assertThat(coverage.getPolicy()).isEqualTo(policyBack);

        coverage.policy(null);
        assertThat(coverage.getPolicy()).isNull();
    }
}
