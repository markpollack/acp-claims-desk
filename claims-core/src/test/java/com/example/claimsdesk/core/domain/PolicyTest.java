package com.example.claimsdesk.core.domain;

import static com.example.claimsdesk.core.domain.ClaimTestSamples.*;
import static com.example.claimsdesk.core.domain.CoverageTestSamples.*;
import static com.example.claimsdesk.core.domain.PolicyHolderTestSamples.*;
import static com.example.claimsdesk.core.domain.PolicyTestSamples.*;
import static org.assertj.core.api.Assertions.assertThat;

import static com.example.claimsdesk.core.domain.EqualsVerifier.verifyEquals;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PolicyTest {

    @Test
    void equalsVerifier() throws Exception {
        verifyEquals(Policy.class);
        Policy policy1 = getPolicySample1();
        Policy policy2 = new Policy();
        assertThat(policy1).isNotEqualTo(policy2);

        policy2.setId(policy1.getId());
        assertThat(policy1).isEqualTo(policy2);

        policy2 = getPolicySample2();
        assertThat(policy1).isNotEqualTo(policy2);
    }

    @Test
    void coverageTest() {
        Policy policy = getPolicyRandomSampleGenerator();
        Coverage coverageBack = getCoverageRandomSampleGenerator();

        policy.addCoverage(coverageBack);
        assertThat(policy.getCoverages()).containsOnly(coverageBack);
        assertThat(coverageBack.getPolicy()).isEqualTo(policy);

        policy.removeCoverage(coverageBack);
        assertThat(policy.getCoverages()).doesNotContain(coverageBack);
        assertThat(coverageBack.getPolicy()).isNull();

        policy.coverages(new HashSet<>(Set.of(coverageBack)));
        assertThat(policy.getCoverages()).containsOnly(coverageBack);
        assertThat(coverageBack.getPolicy()).isEqualTo(policy);

        policy.setCoverages(new HashSet<>());
        assertThat(policy.getCoverages()).doesNotContain(coverageBack);
        assertThat(coverageBack.getPolicy()).isNull();
    }

    @Test
    void claimTest() {
        Policy policy = getPolicyRandomSampleGenerator();
        Claim claimBack = getClaimRandomSampleGenerator();

        policy.addClaim(claimBack);
        assertThat(policy.getClaims()).containsOnly(claimBack);
        assertThat(claimBack.getPolicy()).isEqualTo(policy);

        policy.removeClaim(claimBack);
        assertThat(policy.getClaims()).doesNotContain(claimBack);
        assertThat(claimBack.getPolicy()).isNull();

        policy.claims(new HashSet<>(Set.of(claimBack)));
        assertThat(policy.getClaims()).containsOnly(claimBack);
        assertThat(claimBack.getPolicy()).isEqualTo(policy);

        policy.setClaims(new HashSet<>());
        assertThat(policy.getClaims()).doesNotContain(claimBack);
        assertThat(claimBack.getPolicy()).isNull();
    }

    @Test
    void policyHolderTest() {
        Policy policy = getPolicyRandomSampleGenerator();
        PolicyHolder policyHolderBack = getPolicyHolderRandomSampleGenerator();

        policy.setPolicyHolder(policyHolderBack);
        assertThat(policy.getPolicyHolder()).isEqualTo(policyHolderBack);

        policy.policyHolder(null);
        assertThat(policy.getPolicyHolder()).isNull();
    }
}
