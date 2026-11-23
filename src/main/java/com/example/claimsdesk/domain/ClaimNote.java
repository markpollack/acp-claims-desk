package com.example.claimsdesk.domain;

import com.example.claimsdesk.domain.enumeration.NoteKind;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;

/**
 * The claim's timeline: notes by people, and summaries, drafts and decisions by the agent.
 */
@Schema(description = "The claim's timeline: notes by people, and summaries, drafts and decisions by the agent.")
@Entity
@Table(name = "claim_note")
@SuppressWarnings("common-java:DuplicatedBlocks")
public class ClaimNote implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "sequenceGenerator")
    @SequenceGenerator(name = "sequenceGenerator")
    @Column(name = "id")
    private Long id;

    @NotNull
    @Column(name = "author", nullable = false)
    private String author;

    @NotNull
    @Enumerated(EnumType.STRING)
    @Column(name = "kind", nullable = false)
    private NoteKind kind;

    @Lob
    @Column(name = "body", nullable = false)
    private String body;

    @NotNull
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @ManyToOne(optional = false)
    @NotNull
    @JsonIgnoreProperties(value = { "evidences", "notes", "conversations", "assignedAdjuster", "policy" }, allowSetters = true)
    private Claim claim;

    // jhipster-needle-entity-add-field - JHipster will add fields here

    public Long getId() {
        return this.id;
    }

    public ClaimNote id(Long id) {
        this.setId(id);
        return this;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getAuthor() {
        return this.author;
    }

    public ClaimNote author(String author) {
        this.setAuthor(author);
        return this;
    }

    public void setAuthor(String author) {
        this.author = author;
    }

    public NoteKind getKind() {
        return this.kind;
    }

    public ClaimNote kind(NoteKind kind) {
        this.setKind(kind);
        return this;
    }

    public void setKind(NoteKind kind) {
        this.kind = kind;
    }

    public String getBody() {
        return this.body;
    }

    public ClaimNote body(String body) {
        this.setBody(body);
        return this;
    }

    public void setBody(String body) {
        this.body = body;
    }

    public Instant getCreatedAt() {
        return this.createdAt;
    }

    public ClaimNote createdAt(Instant createdAt) {
        this.setCreatedAt(createdAt);
        return this;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Claim getClaim() {
        return this.claim;
    }

    public void setClaim(Claim claim) {
        this.claim = claim;
    }

    public ClaimNote claim(Claim claim) {
        this.setClaim(claim);
        return this;
    }

    // jhipster-needle-entity-add-getters-setters - JHipster will add getters and setters here

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof ClaimNote)) {
            return false;
        }
        return getId() != null && getId().equals(((ClaimNote) o).getId());
    }

    @Override
    public int hashCode() {
        // see https://vladmihalcea.com/how-to-implement-equals-and-hashcode-using-the-jpa-entity-identifier/
        return getClass().hashCode();
    }

    // prettier-ignore
    @Override
    public String toString() {
        return "ClaimNote{" +
            "id=" + getId() +
            ", author='" + getAuthor() + "'" +
            ", kind='" + getKind() + "'" +
            ", body='" + getBody() + "'" +
            ", createdAt='" + getCreatedAt() + "'" +
            "}";
    }
}
