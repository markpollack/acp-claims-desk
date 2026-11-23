package com.example.claimsdesk.domain;

import com.example.claimsdesk.domain.enumeration.ClaimStatus;
import com.example.claimsdesk.domain.enumeration.Peril;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonIncludeProperties;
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
 * The case being worked.
 */
@Schema(description = "The case being worked.")
@Entity
@Table(name = "claim")
@SuppressWarnings("common-java:DuplicatedBlocks")
public class Claim implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "sequenceGenerator")
    @SequenceGenerator(name = "sequenceGenerator")
    @Column(name = "id")
    private Long id;

    @NotNull
    @Column(name = "claim_number", nullable = false, unique = true)
    private String claimNumber;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false)
    private ClaimStatus status;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "peril", nullable = false)
    private Peril peril;

    @NotNull
    @Column(name = "loss_date", nullable = false)
    private LocalDate lossDate;

    @NotNull
    @Column(name = "reported_date", nullable = false)
    private LocalDate reportedDate;

    @Lob
    @Column(name = "description", nullable = false)
    private String description;

    @NotNull
    @DecimalMin(value = "0")
    @Column(name = "amount_claimed", precision = 21, scale = 2, nullable = false)
    private BigDecimal amountClaimed;

    @DecimalMin(value = "0")
    @Column(name = "amount_approved", precision = 21, scale = 2)
    private BigDecimal amountApproved;

    @OneToMany(fetch = FetchType.LAZY, mappedBy = "claim")
    @JsonIgnoreProperties(value = { "claim" }, allowSetters = true)
    private Set<Evidence> evidences = new HashSet<>();

    @OneToMany(fetch = FetchType.LAZY, mappedBy = "claim")
    @JsonIgnoreProperties(value = { "claim" }, allowSetters = true)
    private Set<ClaimNote> notes = new HashSet<>();

    @OneToMany(fetch = FetchType.LAZY, mappedBy = "claim")
    @JsonIgnoreProperties(value = { "participants", "claim" }, allowSetters = true)
    private Set<Conversation> conversations = new HashSet<>();

    @ManyToOne(fetch = FetchType.LAZY)
    @JsonIncludeProperties({ "id", "login" })
    private User assignedAdjuster;

    @ManyToOne(optional = false)
    @NotNull
    @JsonIgnoreProperties(value = { "coverages", "claims", "policyHolder" }, allowSetters = true)
    private Policy policy;

    // jhipster-needle-entity-add-field - JHipster will add fields here

    public Long getId() {
        return this.id;
    }

    public Claim id(Long id) {
        this.setId(id);
        return this;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getClaimNumber() {
        return this.claimNumber;
    }

    public Claim claimNumber(String claimNumber) {
        this.setClaimNumber(claimNumber);
        return this;
    }

    public void setClaimNumber(String claimNumber) {
        this.claimNumber = claimNumber;
    }

    public ClaimStatus getStatus() {
        return this.status;
    }

    public Claim status(ClaimStatus status) {
        this.setStatus(status);
        return this;
    }

    public void setStatus(ClaimStatus status) {
        this.status = status;
    }

    public Peril getPeril() {
        return this.peril;
    }

    public Claim peril(Peril peril) {
        this.setPeril(peril);
        return this;
    }

    public void setPeril(Peril peril) {
        this.peril = peril;
    }

    public LocalDate getLossDate() {
        return this.lossDate;
    }

    public Claim lossDate(LocalDate lossDate) {
        this.setLossDate(lossDate);
        return this;
    }

    public void setLossDate(LocalDate lossDate) {
        this.lossDate = lossDate;
    }

    public LocalDate getReportedDate() {
        return this.reportedDate;
    }

    public Claim reportedDate(LocalDate reportedDate) {
        this.setReportedDate(reportedDate);
        return this;
    }

    public void setReportedDate(LocalDate reportedDate) {
        this.reportedDate = reportedDate;
    }

    public String getDescription() {
        return this.description;
    }

    public Claim description(String description) {
        this.setDescription(description);
        return this;
    }

    public void setDescription(String description) {
        this.description = description;
    }

    public BigDecimal getAmountClaimed() {
        return this.amountClaimed;
    }

    public Claim amountClaimed(BigDecimal amountClaimed) {
        this.setAmountClaimed(amountClaimed);
        return this;
    }

    public void setAmountClaimed(BigDecimal amountClaimed) {
        this.amountClaimed = amountClaimed;
    }

    public BigDecimal getAmountApproved() {
        return this.amountApproved;
    }

    public Claim amountApproved(BigDecimal amountApproved) {
        this.setAmountApproved(amountApproved);
        return this;
    }

    public void setAmountApproved(BigDecimal amountApproved) {
        this.amountApproved = amountApproved;
    }

    public Set<Evidence> getEvidences() {
        return this.evidences;
    }

    public void setEvidences(Set<Evidence> evidences) {
        if (this.evidences != null) {
            this.evidences.forEach(i -> i.setClaim(null));
        }
        if (evidences != null) {
            evidences.forEach(i -> i.setClaim(this));
        }
        this.evidences = evidences;
    }

    public Claim evidences(Set<Evidence> evidences) {
        this.setEvidences(evidences);
        return this;
    }

    public Claim addEvidence(Evidence evidence) {
        this.evidences.add(evidence);
        evidence.setClaim(this);
        return this;
    }

    public Claim removeEvidence(Evidence evidence) {
        this.evidences.remove(evidence);
        evidence.setClaim(null);
        return this;
    }

    public Set<ClaimNote> getNotes() {
        return this.notes;
    }

    public void setNotes(Set<ClaimNote> claimNotes) {
        if (this.notes != null) {
            this.notes.forEach(i -> i.setClaim(null));
        }
        if (claimNotes != null) {
            claimNotes.forEach(i -> i.setClaim(this));
        }
        this.notes = claimNotes;
    }

    public Claim notes(Set<ClaimNote> claimNotes) {
        this.setNotes(claimNotes);
        return this;
    }

    public Claim addNote(ClaimNote claimNote) {
        this.notes.add(claimNote);
        claimNote.setClaim(this);
        return this;
    }

    public Claim removeNote(ClaimNote claimNote) {
        this.notes.remove(claimNote);
        claimNote.setClaim(null);
        return this;
    }

    public Set<Conversation> getConversations() {
        return this.conversations;
    }

    public void setConversations(Set<Conversation> conversations) {
        if (this.conversations != null) {
            this.conversations.forEach(i -> i.setClaim(null));
        }
        if (conversations != null) {
            conversations.forEach(i -> i.setClaim(this));
        }
        this.conversations = conversations;
    }

    public Claim conversations(Set<Conversation> conversations) {
        this.setConversations(conversations);
        return this;
    }

    public Claim addConversation(Conversation conversation) {
        this.conversations.add(conversation);
        conversation.setClaim(this);
        return this;
    }

    public Claim removeConversation(Conversation conversation) {
        this.conversations.remove(conversation);
        conversation.setClaim(null);
        return this;
    }

    public User getAssignedAdjuster() {
        return this.assignedAdjuster;
    }

    public void setAssignedAdjuster(User user) {
        this.assignedAdjuster = user;
    }

    public Claim assignedAdjuster(User user) {
        this.setAssignedAdjuster(user);
        return this;
    }

    public Policy getPolicy() {
        return this.policy;
    }

    public void setPolicy(Policy policy) {
        this.policy = policy;
    }

    public Claim policy(Policy policy) {
        this.setPolicy(policy);
        return this;
    }

    // jhipster-needle-entity-add-getters-setters - JHipster will add getters and setters here

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Claim)) {
            return false;
        }
        return getId() != null && getId().equals(((Claim) o).getId());
    }

    @Override
    public int hashCode() {
        // see https://vladmihalcea.com/how-to-implement-equals-and-hashcode-using-the-jpa-entity-identifier/
        return getClass().hashCode();
    }

    // prettier-ignore
    @Override
    public String toString() {
        return "Claim{" +
            "id=" + getId() +
            ", claimNumber='" + getClaimNumber() + "'" +
            ", status='" + getStatus() + "'" +
            ", peril='" + getPeril() + "'" +
            ", lossDate='" + getLossDate() + "'" +
            ", reportedDate='" + getReportedDate() + "'" +
            ", description='" + getDescription() + "'" +
            ", amountClaimed=" + getAmountClaimed() +
            ", amountApproved=" + getAmountApproved() +
            "}";
    }
}
