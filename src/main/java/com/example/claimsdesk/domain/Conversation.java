package com.example.claimsdesk.domain;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonIncludeProperties;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.*;
import jakarta.validation.constraints.*;
import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

/**
 * One chat with the agent about one claim: its participants, its ACP session and its working directory.
 */
@Schema(description = "One chat with the agent about one claim: its participants, its ACP session and its working directory.")
@Entity
@Table(name = "conversation")
@SuppressWarnings("common-java:DuplicatedBlocks")
public class Conversation implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    @Id
    @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "sequenceGenerator")
    @SequenceGenerator(name = "sequenceGenerator")
    @Column(name = "id")
    private Long id;

    @Column(name = "acp_session_id", unique = true)
    private String acpSessionId;

    @NotNull
    @Column(name = "working_directory", nullable = false)
    private String workingDirectory;

    @NotNull
    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "rel_conversation__participant",
        joinColumns = @JoinColumn(name = "conversation_id"),
        inverseJoinColumns = @JoinColumn(name = "participant_id")
    )
    @JsonIncludeProperties({ "id", "login" })
    private Set<User> participants = new HashSet<>();

    @ManyToOne(optional = false)
    @NotNull
    @JsonIgnoreProperties(value = { "evidences", "notes", "conversations", "assignedAdjuster", "policy" }, allowSetters = true)
    private Claim claim;

    // jhipster-needle-entity-add-field - JHipster will add fields here

    public Long getId() {
        return this.id;
    }

    public Conversation id(Long id) {
        this.setId(id);
        return this;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getAcpSessionId() {
        return this.acpSessionId;
    }

    public Conversation acpSessionId(String acpSessionId) {
        this.setAcpSessionId(acpSessionId);
        return this;
    }

    public void setAcpSessionId(String acpSessionId) {
        this.acpSessionId = acpSessionId;
    }

    public String getWorkingDirectory() {
        return this.workingDirectory;
    }

    public Conversation workingDirectory(String workingDirectory) {
        this.setWorkingDirectory(workingDirectory);
        return this;
    }

    public void setWorkingDirectory(String workingDirectory) {
        this.workingDirectory = workingDirectory;
    }

    public Instant getCreatedAt() {
        return this.createdAt;
    }

    public Conversation createdAt(Instant createdAt) {
        this.setCreatedAt(createdAt);
        return this;
    }

    public void setCreatedAt(Instant createdAt) {
        this.createdAt = createdAt;
    }

    public Set<User> getParticipants() {
        return this.participants;
    }

    public void setParticipants(Set<User> users) {
        this.participants = users;
    }

    public Conversation participants(Set<User> users) {
        this.setParticipants(users);
        return this;
    }

    public Conversation addParticipant(User user) {
        this.participants.add(user);
        return this;
    }

    public Conversation removeParticipant(User user) {
        this.participants.remove(user);
        return this;
    }

    public Claim getClaim() {
        return this.claim;
    }

    public void setClaim(Claim claim) {
        this.claim = claim;
    }

    public Conversation claim(Claim claim) {
        this.setClaim(claim);
        return this;
    }

    // jhipster-needle-entity-add-getters-setters - JHipster will add getters and setters here

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Conversation)) {
            return false;
        }
        return getId() != null && getId().equals(((Conversation) o).getId());
    }

    @Override
    public int hashCode() {
        // see https://vladmihalcea.com/how-to-implement-equals-and-hashcode-using-the-jpa-entity-identifier/
        return getClass().hashCode();
    }

    // prettier-ignore
    @Override
    public String toString() {
        return "Conversation{" +
            "id=" + getId() +
            ", acpSessionId='" + getAcpSessionId() + "'" +
            ", workingDirectory='" + getWorkingDirectory() + "'" +
            ", createdAt='" + getCreatedAt() + "'" +
            "}";
    }
}
