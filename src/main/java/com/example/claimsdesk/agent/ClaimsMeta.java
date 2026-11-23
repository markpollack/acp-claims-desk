package com.example.claimsdesk.agent;

import com.agentclientprotocol.sdk.error.AcpErrorCodes;
import com.agentclientprotocol.sdk.error.AcpProtocolException;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

/**
 * The claims desk's keys in ACP {@code _meta}: the claim a conversation is about, on {@code session/new}, and the
 * person acting, on {@code session/new} and every {@code session/prompt}. The application sets the actor from the
 * authenticated principal on the server; nothing the browser sends becomes the actor.
 */
public final class ClaimsMeta {

    public static final String CLAIM = "claimsdesk.claim";
    public static final String ACTOR = "claimsdesk.actor";

    private ClaimsMeta() {}

    /** The person acting: their login and authorities. */
    public record Actor(String login, List<String> authorities) {
        Map<String, Object> toMap() {
            return Map.of("login", login, "authorities", authorities);
        }
    }

    public static Map<String, Object> forSession(String claimNumber, Actor actor) {
        return Map.of(CLAIM, claimNumber, ACTOR, actor.toMap());
    }

    public static Map<String, Object> forPrompt(Actor actor) {
        return Map.of(ACTOR, actor.toMap());
    }

    static String claimNumber(@Nullable Map<String, Object> meta) {
        Object claim = meta == null ? null : meta.get(CLAIM);
        if (!(claim instanceof String claimNumber) || !claimNumber.matches("CLM-\\d{4}-\\d{4}")) {
            throw new AcpProtocolException(AcpErrorCodes.INVALID_PARAMS, "session/new needs _meta." + CLAIM + ", a claim number");
        }
        return claimNumber;
    }

    static @Nullable Object actor(@Nullable Map<String, Object> meta) {
        return meta == null ? null : meta.get(ACTOR);
    }
}
