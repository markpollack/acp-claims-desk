package com.example.claimsdesk.agent;

import com.agentclientprotocol.sdk.agent.support.invocation.AcpInvocationContext;
import com.agentclientprotocol.sdk.agent.support.invocation.AcpMethodParameter;
import com.agentclientprotocol.sdk.agent.support.resolver.ArgumentResolver;
import com.agentclientprotocol.sdk.error.AcpErrorCodes;
import com.agentclientprotocol.sdk.error.AcpProtocolException;
import com.agentclientprotocol.sdk.spec.AcpSchema.NewSessionRequest;
import com.agentclientprotocol.sdk.spec.AcpSchema.PromptRequest;
import java.util.Map;

/**
 * Gives a handler method its caller: an {@link Actor} parameter is read from the {@code _meta} of the request being
 * handled, each time, so in a shared conversation every prompt is attributed to the person who sent it.
 */
public final class ActorResolver implements ArgumentResolver {

    @Override
    public boolean supportsParameter(AcpMethodParameter parameter) {
        return parameter.getParameterType() == Actor.class;
    }

    @Override
    public Actor resolveArgument(AcpMethodParameter parameter, AcpInvocationContext context) {
        Map<String, Object> meta = switch (context.getRequest()) {
            case PromptRequest prompt -> prompt.meta();
            case NewSessionRequest session -> session.meta();
            default -> null;
        };
        Actor actor = ClaimsMeta.actor(meta);
        if (actor == null) {
            throw new AcpProtocolException(AcpErrorCodes.INVALID_PARAMS, "The request needs _meta." + ClaimsMeta.ACTOR);
        }
        return actor;
    }
}
