package com.example.claimsdesk.core.claims;

import com.example.claimsdesk.agent.Actor;
import com.example.claimsdesk.agent.ClaimsAgentProperties;
import com.example.claimsdesk.core.AuthoritiesConstants;
import com.example.claimsdesk.core.Transactions;
import com.example.claimsdesk.core.data.ConversationRepository;
import com.example.claimsdesk.core.data.CoverageRepository;
import com.example.claimsdesk.core.data.EvidenceRepository;
import com.example.claimsdesk.core.domain.Claim;
import com.example.claimsdesk.core.domain.Conversation;
import com.example.claimsdesk.core.domain.User;
import com.example.claimsdesk.core.domain.enumeration.EvidenceKind;
import com.example.claimsdesk.core.domain.enumeration.Peril;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * What the claim page shows beside the claim itself, for a person who may see the claim: the policyholder, the amounts
 * with the payable maximum the code computes ({@link ClaimDecisionService#payableMaximum}), the evidence, and the
 * people on the claim. Read only. No figure here comes from the agent.
 */
public class ClaimParticularsService {

    /**
     * The claim's amounts: claimed, the policy's deductible (clause 4.1), the limit for the claim's peril (clause 5.1;
     * none when the policy does not cover it), the most the policy pays, the amount approved, and the adjuster's
     * approval limit.
     */
    public record Amounts(
        BigDecimal claimed,
        BigDecimal deductible,
        Peril peril,
        @Nullable BigDecimal perilLimit,
        BigDecimal payableMaximum,
        @Nullable BigDecimal approved,
        BigDecimal adjusterLimit
    ) {}

    public record EvidenceItem(Long id, EvidenceKind kind, String fileName, @Nullable String description) {}

    /** A person on the claim: its assigned adjuster, or someone who has been in its conversation. */
    public record PersonOnClaim(String login, @Nullable String firstName, String role, boolean assigned) {}

    public record Particulars(String policyHolder, Amounts amounts, List<EvidenceItem> evidence, List<PersonOnClaim> people) {}

    private final Transactions tx;
    private final ClaimAccess claimAccess;
    private final ClaimDecisionService decisions;
    private final CoverageRepository coverageRepository;
    private final EvidenceRepository evidenceRepository;
    private final ConversationRepository conversationRepository;
    private final BigDecimal adjusterLimit;

    public ClaimParticularsService(
        Transactions tx,
        ClaimAccess claimAccess,
        ClaimDecisionService decisions,
        CoverageRepository coverageRepository,
        EvidenceRepository evidenceRepository,
        ConversationRepository conversationRepository,
        ClaimsAgentProperties properties
    ) {
        this.tx = tx;
        this.claimAccess = claimAccess;
        this.decisions = decisions;
        this.coverageRepository = coverageRepository;
        this.evidenceRepository = evidenceRepository;
        this.conversationRepository = conversationRepository;
        this.adjusterLimit = properties.adjusterLimit();
    }

    public Particulars particulars(Long claimId, Actor actor) {
        return tx.read(() -> {
            Claim claim = claimAccess.claim(claimId, actor);
            return new Particulars(claim.getPolicy().getPolicyHolder().getName(), amounts(claim), evidence(claimId), people(claim));
        });
    }

    private Amounts amounts(Claim claim) {
        BigDecimal perilLimit = coverageRepository
            .findFirstByPolicyIdAndPeril(claim.getPolicy().getId(), claim.getPeril())
            .map(coverage -> coverage.getCoverageLimit())
            .orElse(null);
        return new Amounts(
            claim.getAmountClaimed(),
            claim.getPolicy().getDeductible(),
            claim.getPeril(),
            perilLimit,
            decisions.payableMaximum(claim),
            claim.getAmountApproved(),
            adjusterLimit
        );
    }

    private List<EvidenceItem> evidence(Long claimId) {
        return evidenceRepository
            .findByClaimId(claimId)
            .stream()
            .map(evidence -> new EvidenceItem(evidence.getId(), evidence.getKind(), evidence.getFileName(), evidence.getDescription()))
            .toList();
    }

    private List<PersonOnClaim> people(Claim claim) {
        Map<String, PersonOnClaim> people = new LinkedHashMap<>();
        User adjuster = claim.getAssignedAdjuster();
        if (adjuster != null) {
            people.put(adjuster.getLogin(), new PersonOnClaim(adjuster.getLogin(), adjuster.getFirstName(), "adjuster", true));
        }
        List<User> participants = new ArrayList<>();
        conversationRepository
            .findByClaimIdWithParticipants(claim.getId())
            .stream()
            .map(Conversation::getParticipants)
            .forEach(participants::addAll);
        participants
            .stream()
            .sorted(Comparator.comparing(User::getLogin))
            .forEach(user ->
                people.putIfAbsent(user.getLogin(), new PersonOnClaim(user.getLogin(), user.getFirstName(), role(user), false))
            );
        return List.copyOf(people.values());
    }

    private static String role(User user) {
        return user
            .getAuthorities()
            .stream()
            .anyMatch(a -> AuthoritiesConstants.SUPERVISOR.equals(a.getName()))
            ? "supervisor"
            : "adjuster";
    }
}
