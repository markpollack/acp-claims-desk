package com.example.claimsdesk.quarkus;

import com.example.claimsdesk.core.ClaimsDeskCore;
import com.example.claimsdesk.core.domain.Authority;
import com.example.claimsdesk.core.domain.User;
import com.example.claimsdesk.core.users.LoginRefusedException;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import javax.crypto.Mac;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/**
 * Sign-in: {@code POST /api/authenticate} checks the login and password and answers the contract's JWT (header
 * {@code {"alg":"HS512"}}, claims {@code sub}, {@code exp}, {@code auth}, {@code iat}, {@code userId}), signed here with
 * the JDK's HMAC, as the other apps write it; {@code GET /api/authenticate} says whether the request's token is valid.
 * Who may sign in, and the password, are the core's ({@code UserService.signIn}); SmallRye JWT checks the token on
 * every request.
 */
@Path("/api/authenticate")
public class AuthenticateResource {

    public record Login(@NotNull @Size(min = 1, max = 254) String username, @NotNull @Size(min = 4, max = 100) String password, boolean rememberMe) {}

    private static final ObjectMapper COMPACT = new ObjectMapper();

    private final ClaimsDeskCore core;
    private final SecurityIdentity identity;
    private final SecretKey key;
    private final long validity;
    private final long validityRememberMe;

    AuthenticateResource(
        ClaimsDeskCore core,
        SecurityIdentity identity,
        @ConfigProperty(name = "claims-desk.jwt.base64-secret") String secret,
        @ConfigProperty(name = "claims-desk.jwt.token-validity-in-seconds") long validity,
        @ConfigProperty(name = "claims-desk.jwt.token-validity-in-seconds-for-remember-me") long validityRememberMe
    ) {
        this.core = core;
        this.identity = identity;
        this.key = new SecretKeySpec(Base64.getDecoder().decode(secret), "HmacSHA512");
        this.validity = validity;
        this.validityRememberMe = validityRememberMe;
    }

    @POST
    @Transactional
    public Response authorize(@Valid Login login) throws Exception {
        User user;
        try {
            user = core.userService().signIn(login.username(), login.password());
        } catch (LoginRefusedException e) {
            throw new BadCredentials();
        }
        long now = Instant.now().getEpochSecond();
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("sub", user.getLogin());
        claims.put("exp", now + (login.rememberMe() ? validityRememberMe : validity));
        claims.put("auth", user.getAuthorities().stream().map(Authority::getName).sorted().collect(Collectors.joining(" ")));
        claims.put("iat", now);
        claims.put("userId", user.getId());
        String jwt = sign(claims);
        return Response.ok(Map.of("id_token", jwt), MediaType.APPLICATION_JSON).header("Authorization", "Bearer " + jwt).build();
    }

    @GET
    public Response isAuthenticated() {
        return Response.status(identity.isAnonymous() ? Response.Status.UNAUTHORIZED : Response.Status.NO_CONTENT).build();
    }

    private String sign(Map<String, Object> claims) throws Exception {
        Base64.Encoder base64 = Base64.getUrlEncoder().withoutPadding();
        String unsigned =
            base64.encodeToString("{\"alg\":\"HS512\"}".getBytes(StandardCharsets.UTF_8)) + "." + base64.encodeToString(COMPACT.writeValueAsBytes(claims));
        Mac mac = Mac.getInstance("HmacSHA512");
        mac.init(key);
        return unsigned + "." + base64.encodeToString(mac.doFinal(unsigned.getBytes(StandardCharsets.US_ASCII)));
    }

    /** A wrong login or password: 401, {@code Bad credentials} ({@link Problems}). */
    static class BadCredentials extends RuntimeException {

        BadCredentials() {
            super("Bad credentials");
        }
    }
}
