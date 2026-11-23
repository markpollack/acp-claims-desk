package com.example.claimsdesk.agent;

import com.agentclientprotocol.sdk.error.AcpErrorCodes;
import com.agentclientprotocol.sdk.error.AcpProtocolException;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * The claims desk's keys in ACP {@code _meta}. On {@code session/new}: the claim the conversation is about and its
 * policy. On {@code session/new}, every {@code session/prompt}, every permission request and every answer: the
 * person acting. In a shared conversation each prompt and each answer carries its own sender; the session has no
 * "current user".
 */
public final class ClaimsMeta {

    public static final String CLAIM = "claimsdesk.claim";
    public static final String POLICY = "claimsdesk.policy";
    public static final String ACTOR = "claimsdesk.actor";

    private ClaimsMeta() {}

    public static Map<String, Object> forSession(String claimNumber, String policyNumber, Actor actor) {
        return Map.of(CLAIM, claimNumber, POLICY, policyNumber, ACTOR, actor.toMap());
    }

    /** For a prompt, a permission request or a permission answer: who it comes from. */
    public static Map<String, Object> from(Actor actor) {
        return Map.of(ACTOR, actor.toMap());
    }

    static String claimNumber(@Nullable Map<String, Object> meta) {
        return required(meta, CLAIM, "CLM-\\d{4}-\\d{4}");
    }

    static String policyNumber(@Nullable Map<String, Object> meta) {
        return required(meta, POLICY, "HG-\\d{6}");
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
