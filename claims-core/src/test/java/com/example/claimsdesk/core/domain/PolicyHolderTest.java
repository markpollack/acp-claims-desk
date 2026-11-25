package com.example.claimsdesk.core.domain;

import static com.example.claimsdesk.core.domain.PolicyHolderTestSamples.*;
import static com.example.claimsdesk.core.domain.PolicyTestSamples.*;
import static org.assertj.core.api.Assertions.assertThat;

import static com.example.claimsdesk.core.domain.EqualsVerifier.verifyEquals;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PolicyHolderTest {

    @Test
    void equalsVerifier() throws Exception {
        verifyEquals(PolicyHolder.class);
        PolicyHolder policyHolder1 = getPolicyHolderSample1();
        PolicyHolder policyHolder2 = new PolicyHolder();
        assertThat(policyHolder1).isNotEqualTo(policyHolder2);

        policyHolder2.setId(policyHolder1.getId());
        assertThat(policyHolder1).isEqualTo(policyHolder2);

        policyHolder2 = getPolicyHolderSample2();
        assertThat(policyHolder1).isNotEqualTo(policyHolder2);
    }

    @Test
    void policyTest() {
        PolicyHolder policyHolder = getPolicyHolderRandomSampleGenerator();
        Policy policyBack = getPolicyRandomSampleGenerator();

        policyHolder.addPolicy(policyBack);
        assertThat(policyHolder.getPolicies()).containsOnly(policyBack);
        assertThat(policyBack.getPolicyHolder()).isEqualTo(policyHolder);

        policyHolder.removePolicy(policyBack);
        assertThat(policyHolder.getPolicies()).doesNotContain(policyBack);
        assertThat(policyBack.getPolicyHolder()).isNull();

        policyHolder.policies(new HashSet<>(Set.of(policyBack)));
        assertThat(policyHolder.getPolicies()).containsOnly(policyBack);
        assertThat(policyBack.getPolicyHolder()).isEqualTo(policyHolder);

        policyHolder.setPolicies(new HashSet<>());
        assertThat(policyHolder.getPolicies()).doesNotContain(policyBack);
        assertThat(policyBack.getPolicyHolder()).isNull();
    }
}
