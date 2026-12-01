package com.example.claimsdesk.agent;

import com.agentclientprotocol.sdk.error.AcpErrorCodes;
import com.agentclientprotocol.sdk.error.AcpProtocolException;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * The claims desk's keys in ACP {@code _meta}. On {@code session/new}: the claim the conversation is about, its
 * policy, and the most the policy pays on it, as the claims service computes it (context for the agent's draft; the
 * service checks the amount again when a person approves). On the agent's own approval request: the claim and the
 * amount it asks a person to approve, which the application checks and never takes as a decision.
 *
 * <p>Who is acting is not a key of the claims desk's: every {@code session/prompt} names its sender as the SDK's
 * {@link com.agentclientprotocol.sdk.spec.AcpCaller} ({@link Actor#toCaller()}), the SDK passes the turn's caller on to
 * each permission request the turn asks, and each answer carries the caller of the person who answered.
 */
public final class ClaimsMeta {

    public static final String CLAIM = "claimsdesk.claim";
    public static final String POLICY = "claimsdesk.policy";
    public static final String APPROVAL = "claimsdesk.approval";
    public static final String PAYABLE = "claimsdesk.payable";

    /** What the agent asks a person to approve: a claim and an amount in whole dollars, digits only. */
    public record Approval(String claimNumber, String amount) {}

    private ClaimsMeta() {}

    /** For {@code session/new}: the claim, its policy and the payable maximum in whole dollars. */
    public static Map<String, Object> forSession(String claimNumber, String policyNumber, String payableMaximum) {
        return Map.of(CLAIM, claimNumber, POLICY, policyNumber, PAYABLE, payableMaximum);
    }

    /** For the agent's approval request: what it asks to be approved. The SDK adds the turn's caller. */
    public static Map<String, Object> forApproval(Approval approval) {
        return Map.of(APPROVAL, Map.of("claimNumber", approval.claimNumber(), "amount", approval.amount()));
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

    private static String required(@Nullable Map<String, Object> meta, String key, String pattern) {
        Object value = meta == null ? null : meta.get(key);
        if (!(value instanceof String text) || !text.matches(pattern)) {
            throw new AcpProtocolException(AcpErrorCodes.INVALID_PARAMS, "session/new needs _meta." + key);
        }
        return text;
    }
}
