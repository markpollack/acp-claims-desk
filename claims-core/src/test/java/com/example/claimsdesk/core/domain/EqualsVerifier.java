package com.example.claimsdesk.core.domain;

import static org.assertj.core.api.Assertions.assertThat;

/** An entity's equality before it is stored: equal to itself only, with one hash code for every new instance. */
final class EqualsVerifier {

    private EqualsVerifier() {}

    static <T> void verifyEquals(Class<T> type) throws Exception {
        T one = type.getConstructor().newInstance();
        assertThat(one.toString()).isNotNull();
        assertThat(one).isEqualTo(one).hasSameHashCodeAs(one).isNotEqualTo(new Object()).isNotEqualTo(null);
        T other = type.getConstructor().newInstance();
        assertThat(one).isNotEqualTo(other).hasSameHashCodeAs(other);
    }
}
