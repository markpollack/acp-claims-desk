package com.example.claimsdesk.quarkus;

import com.example.claimsdesk.core.ClaimsDeskCore;
import com.example.claimsdesk.core.domain.Authority;
import com.example.claimsdesk.core.domain.User;
import com.example.claimsdesk.core.users.LoginRefusedException;
import io.quarkus.security.identity.SecurityIdentity;
import io.smallrye.jwt.algorithm.SignatureAlgorithm;
import io.smallrye.jwt.build.Jwt;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.Response;
import java.time.Instant;
import java.util.Base64;
import java.util.Map;
import java.util.stream.Collectors;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.eclipse.microprofile.config.inject.ConfigProperty;

/**
 * Sign-in: {@code POST /api/authenticate} checks the login and password and answers the Spring Boot app's JWT (HS512,
 * {@code sub}, {@code auth}, {@code userId}); {@code GET /api/authenticate} says whether the request's token is valid.
 * Who may sign in is the core's ({@code UserService.loginUser}); SmallRye JWT checks the token on every request.
 */
@Path("/api/authenticate")
public class AuthenticateResource {

    public record Login(@NotNull @Size(min = 1, max = 254) String username, @NotNull @Size(min = 4, max = 100) String password, boolean rememberMe) {}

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
    public Response authorize(@Valid Login login) {
        User user;
        try {
            user = core.userService().loginUser(login.username());
        } catch (LoginRefusedException e) {
            throw new BadCredentials();
        }
        if (!CoreWiring.PASSWORDS.matches(login.password(), user.getPassword())) {
            throw new BadCredentials();
        }
        long now = Instant.now().getEpochSecond();
        String jwt = Jwt.subject(user.getLogin())
            .expiresAt(now + (login.rememberMe() ? validityRememberMe : validity))
            .claim("auth", user.getAuthorities().stream().map(Authority::getName).sorted().collect(Collectors.joining(" ")))
            .issuedAt(now)
            .claim("userId", user.getId())
            .jws()
            .algorithm(SignatureAlgorithm.HS512)
            .sign(key);
        return Response.ok(Map.of("id_token", jwt)).header("Authorization", "Bearer " + jwt).build();
    }

    @GET
    public Response isAuthenticated() {
        return Response.status(identity.isAnonymous() ? Response.Status.UNAUTHORIZED : Response.Status.NO_CONTENT).build();
    }

    /** A wrong login or password: 401, {@code Bad credentials} ({@link Problems}). */
    static class BadCredentials extends RuntimeException {

        BadCredentials() {
            super("Bad credentials");
        }
    }
}
