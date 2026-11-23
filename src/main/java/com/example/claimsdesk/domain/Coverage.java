package com.example.claimsdesk.domain;

import com.example.claimsdesk.domain.enumeration.Peril;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;

/**
 * What the policy pays for one peril, at most, per claim. A peril with no Coverage is not covered.
 */
@Schema(description = "What the policy pays for one peril, at most, per claim. A peril with no Coverage is not covered.")
@Entity
@Table(name = "coverage")
@SuppressWarnings("common-java:DuplicatedBlocks")
public class Coverage implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "sequenceGenerator")
    @SequenceGenerator(name = "sequenceGenerator")
    @Column(name = "id")
    private Long id;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "peril", nullable = false)
    private Peril peril;

    @NotNull
    @DecimalMin(value = "0")
    @Column(name = "coverage_limit", precision = 21, scale = 2, nullable = false)
    private BigDecimal coverageLimit;

    @ManyToOne(optional = false)
    @NotNull
    @JsonIgnoreProperties(value = { "coverages", "claims", "policyHolder" }, allowSetters = true)
    private Policy policy;

    // jhipster-needle-entity-add-field - JHipster will add fields here

    public Long getId() {
        return this.id;
    }

    public Coverage id(Long id) {
        this.setId(id);
        return this;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Peril getPeril() {
        return this.peril;
    }

    public Coverage peril(Peril peril) {
        this.setPeril(peril);
        return this;
    }

    public void setPeril(Peril peril) {
        this.peril = peril;
    }

    public BigDecimal getCoverageLimit() {
        return this.coverageLimit;
    }

    public Coverage coverageLimit(BigDecimal coverageLimit) {
        this.setCoverageLimit(coverageLimit);
        return this;
    }

    public void setCoverageLimit(BigDecimal coverageLimit) {
        this.coverageLimit = coverageLimit;
    }

    public Policy getPolicy() {
        return this.policy;
    }

    public void setPolicy(Policy policy) {
        this.policy = policy;
    }

    public Coverage policy(Policy policy) {
        this.setPolicy(policy);
        return this;
    }

    // jhipster-needle-entity-add-getters-setters - JHipster will add getters and setters here

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Coverage)) {
            return false;
        }
        return getId() != null && getId().equals(((Coverage) o).getId());
    }

    @Override
    public int hashCode() {
        // see https://vladmihalcea.com/how-to-implement-equals-and-hashcode-using-the-jpa-entity-identifier/
        return getClass().hashCode();
    }

    // prettier-ignore
    @Override
    public String toString() {
        return "Coverage{" +
            "id=" + getId() +
            ", peril='" + getPeril() + "'" +
            ", coverageLimit=" + getCoverageLimit() +
            "}";
    }
}
