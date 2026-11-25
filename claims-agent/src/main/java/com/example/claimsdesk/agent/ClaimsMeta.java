package com.example.claimsdesk.agent;

import com.agentclientprotocol.sdk.error.AcpErrorCodes;
import com.agentclientprotocol.sdk.error.AcpProtocolException;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * The claims desk's keys in ACP {@code _meta}. On {@code session/new}: the claim the conversation is about, its
 * policy, and the most the policy pays on it, as the claims service computes it (context for the agent's draft; the
 * service checks the amount again when a person approves). On {@code session/new}, every {@code session/prompt}, every permission request and every answer: the
 * person acting. In a shared conversation each prompt and each answer carries its own sender; the session has no
 * "current user". On the agent's own approval request: the claim and the amount it asks a person to approve, which the
 * application checks and never takes as a decision.
 */
public final class ClaimsMeta {

    public static final String CLAIM = "claimsdesk.claim";
    public static final String POLICY = "claimsdesk.policy";
    public static final String ACTOR = "claimsdesk.actor";
    public static final String APPROVAL = "claimsdesk.approval";
    public static final String PAYABLE = "claimsdesk.payable";

    /** What the agent asks a person to approve: a claim and an amount in whole dollars, digits only. */
    public record Approval(String claimNumber, String amount) {}

    private ClaimsMeta() {}

    /** For {@code session/new}: the claim, its policy, the payable maximum in whole dollars, and who opens it. */
    public static Map<String, Object> forSession(String claimNumber, String policyNumber, String payableMaximum, Actor actor) {
        return Map.of(CLAIM, claimNumber, POLICY, policyNumber, PAYABLE, payableMaximum, ACTOR, actor.toMap());
    }

    /** For a prompt, a permission request or a permission answer: who it comes from. */
    public static Map<String, Object> from(Actor actor) {
        return Map.of(ACTOR, actor.toMap());
    }

    /** For the agent's approval request: what it asks to be approved, and in whose turn. */
    public static Map<String, Object> forApproval(Approval approval, Actor actor) {
        return Map.of(APPROVAL, Map.of("claimNumber", approval.claimNumber(), "amount", approval.amount()), ACTOR, actor.toMap());
    }

    /** The approval a permission request asks for, or {@code null} if it is not an approval request. */
    public static @Nullable Approval approval(@Nullable Map<String, Object> meta) {
        Object value = meta == null ? null : meta.get(APPROVAL);
        if (value instanceof Map<?, ?> map && map.get("claimNumber") instanceof String claim && map.get("amount") instanceof String amount) {
            return new Approval(claim, amount);
        }
        return null;
    }

    static String claimNumber(@Nullable Map<String, Object> meta) {
        return required(meta, CLAIM, "CLM-\\d{4}-\\d{4}");
    }

    static String policyNumber(@Nullable Map<String, Object> meta) {
        return required(meta, POLICY, "HG-\\d{6}");
    }

    static String payableMaximum(@Nullable Map<String, Object> meta) {
        return required(meta, PAYABLE, "\\d{1,12}");
    }

    /** The person acting, or {@code null} if {@code _meta} names none. */
    public static @Nullable Actor actor(@Nullable Map<String, Object> meta) {
        Object actor = meta == null ? null : meta.get(ACTOR);
        return actor == null ? null : Actor.fromMap(actor);
    }

    private static String required(@Nullable Map<String, Object> meta, String key, String pattern) {
        Object value = meta == null ? null : meta.get(key);
        if (!(value instanceof String text) || !text.matches(pattern)) {
            throw new AcpProtocolException(AcpErrorCodes.INVALID_PARAMS, "session/new needs _meta." + key);
        }
        return text;
    }
}
