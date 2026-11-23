package com.example.claimsdesk.domain;

import com.example.claimsdesk.domain.enumeration.PolicyStatus;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.Set;

/**
 * The contract. Its rules are in the wording file, which is copied into each conversation's directory.
 */
@Schema(description = "The contract. Its rules are in the wording file, which is copied into each conversation's directory.")
@Entity
@Table(name = "policy")
@SuppressWarnings("common-java:DuplicatedBlocks")
public class Policy implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "sequenceGenerator")
    @SequenceGenerator(name = "sequenceGenerator")
    @Column(name = "id")
    private Long id;

    @NotNull
    @Column(name = "policy_number", nullable = false, unique = true)
    private String policyNumber;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private PolicyStatus status;

    @NotNull
    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @NotNull
    @Column(name = "end_date", nullable = false)
    private LocalDate endDate;

    @NotNull
    @DecimalMin(value = "0")
    @Column(name = "deductible", precision = 21, scale = 2, nullable = false)
    private BigDecimal deductible;

    @NotNull
    @Column(name = "wording_file", nullable = false)
    private String wordingFile;

    @OneToMany(fetch = FetchType.LAZY, mappedBy = "policy")
    @JsonIgnoreProperties(value = { "policy" }, allowSetters = true)
    private Set<Coverage> coverages = new HashSet<>();

    @OneToMany(fetch = FetchType.LAZY, mappedBy = "policy")
    @JsonIgnoreProperties(value = { "evidences", "notes", "conversations", "assignedAdjuster", "policy" }, allowSetters = true)
    private Set<Claim> claims = new HashSet<>();

    @ManyToOne(optional = false)
    @NotNull
    @JsonIgnoreProperties(value = { "policies" }, allowSetters = true)
    private PolicyHolder policyHolder;

    // jhipster-needle-entity-add-field - JHipster will add fields here

    public Long getId() {
        return this.id;
    }

    public Policy id(Long id) {
        this.setId(id);
        return this;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getPolicyNumber() {
        return this.policyNumber;
    }

    public Policy policyNumber(String policyNumber) {
        this.setPolicyNumber(policyNumber);
        return this;
    }

    public void setPolicyNumber(String policyNumber) {
        this.policyNumber = policyNumber;
    }

    public PolicyStatus getStatus() {
        return this.status;
    }

    public Policy status(PolicyStatus status) {
        this.setStatus(status);
        return this;
    }

    public void setStatus(PolicyStatus status) {
        this.status = status;
    }

    public LocalDate getStartDate() {
        return this.startDate;
    }

    public Policy startDate(LocalDate startDate) {
        this.setStartDate(startDate);
        return this;
    }

    public void setStartDate(LocalDate startDate) {
        this.startDate = startDate;
    }

    public LocalDate getEndDate() {
        return this.endDate;
    }

    public Policy endDate(LocalDate endDate) {
        this.setEndDate(endDate);
        return this;
    }

    public void setEndDate(LocalDate endDate) {
        this.endDate = endDate;
    }

    public BigDecimal getDeductible() {
        return this.deductible;
    }

    public Policy deductible(BigDecimal deductible) {
        this.setDeductible(deductible);
        return this;
    }

    public void setDeductible(BigDecimal deductible) {
        this.deductible = deductible;
    }

    public String getWordingFile() {
        return this.wordingFile;
    }

    public Policy wordingFile(String wordingFile) {
        this.setWordingFile(wordingFile);
        return this;
    }

    public void setWordingFile(String wordingFile) {
        this.wordingFile = wordingFile;
    }

    public Set<Coverage> getCoverages() {
        return this.coverages;
    }

    public void setCoverages(Set<Coverage> coverages) {
        if (this.coverages != null) {
            this.coverages.forEach(i -> i.setPolicy(null));
        }
        if (coverages != null) {
            coverages.forEach(i -> i.setPolicy(this));
        }
        this.coverages = coverages;
    }

    public Policy coverages(Set<Coverage> coverages) {
        this.setCoverages(coverages);
        return this;
    }

    public Policy addCoverage(Coverage coverage) {
        this.coverages.add(coverage);
        coverage.setPolicy(this);
        return this;
    }

    public Policy removeCoverage(Coverage coverage) {
        this.coverages.remove(coverage);
        coverage.setPolicy(null);
        return this;
    }

    public Set<Claim> getClaims() {
        return this.claims;
    }

    public void setClaims(Set<Claim> claims) {
        if (this.claims != null) {
            this.claims.forEach(i -> i.setPolicy(null));
        }
        if (claims != null) {
            claims.forEach(i -> i.setPolicy(this));
        }
        this.claims = claims;
    }

    public Policy claims(Set<Claim> claims) {
        this.setClaims(claims);
        return this;
    }

    public Policy addClaim(Claim claim) {
        this.claims.add(claim);
        claim.setPolicy(this);
        return this;
    }

    public Policy removeClaim(Claim claim) {
        this.claims.remove(claim);
        claim.setPolicy(null);
        return this;
    }

    public PolicyHolder getPolicyHolder() {
        return this.policyHolder;
    }

    public void setPolicyHolder(PolicyHolder policyHolder) {
        this.policyHolder = policyHolder;
    }

    public Policy policyHolder(PolicyHolder policyHolder) {
        this.setPolicyHolder(policyHolder);
        return this;
    }

    // jhipster-needle-entity-add-getters-setters - JHipster will add getters and setters here

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Policy)) {
            return false;
        }
        return getId() != null && getId().equals(((Policy) o).getId());
    }

    @Override
    public int hashCode() {
        // see https://vladmihalcea.com/how-to-implement-equals-and-hashcode-using-the-jpa-entity-identifier/
        return getClass().hashCode();
    }

    // prettier-ignore
    @Override
    public String toString() {
        return "Policy{" +
            "id=" + getId() +
            ", policyNumber='" + getPolicyNumber() + "'" +
            ", status='" + getStatus() + "'" +
            ", startDate='" + getStartDate() + "'" +
            ", endDate='" + getEndDate() + "'" +
            ", deductible=" + getDeductible() +
            ", wordingFile='" + getWordingFile() + "'" +
            "}";
    }
}
