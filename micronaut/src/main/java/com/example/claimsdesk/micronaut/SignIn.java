package com.example.claimsdesk.micronaut;

import com.example.claimsdesk.core.domain.Authority;
import com.example.claimsdesk.core.domain.User;
import com.example.claimsdesk.core.users.LoginRefusedException;
import com.example.claimsdesk.core.users.PasswordHasher;
import com.example.claimsdesk.core.users.UserService;
import io.micronaut.context.annotation.Value;
import io.micronaut.core.annotation.Introspected;
import io.micronaut.core.annotation.Nullable;
import io.micronaut.http.HttpHeaders;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.HttpStatus;
import io.micronaut.http.annotation.Body;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.Post;
import io.micronaut.scheduling.TaskExecutors;
import io.micronaut.scheduling.annotation.ExecuteOn;
import io.micronaut.security.authentication.Authentication;
import io.micronaut.security.token.generator.TokenGenerator;
import io.micronaut.transaction.annotation.Transactional;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * {@code /api/authenticate}: sign in with a login (or e-mail) and password for the contract's JWT, and check a token.
 * The core decides who may sign in ({@link UserService#loginUser}); the password is checked against the stored BCrypt
 * hash; the token is signed HS512 with Micronaut's configured secret.
 */
@Controller("/api/authenticate")
@ExecuteOn(TaskExecutors.BLOCKING)
class SignIn {

    @Introspected
    record Login(@NotNull @Size(min = 1, max = 254) String username, @NotNull @Size(min = 4, max = 100) String password, boolean rememberMe) {}

    /** A refused sign-in: 401 {@code Bad credentials}, also for a user not activated. */
    static class BadCredentials extends RuntimeException {

        BadCredentials() {
            super("Bad credentials");
        }
    }

    private final UserService users;
    private final PasswordHasher passwords;
    private final TokenGenerator tokens;
    private final long validity;
    private final long validityRememberMe;

    SignIn(
        UserService users,
        PasswordHasher passwords,
        TokenGenerator tokens,
        @Value("${claims-desk.jwt.token-validity-in-seconds:86400}") long validity,
        @Value("${claims-desk.jwt.token-validity-in-seconds-for-remember-me:2592000}") long validityRememberMe
    ) {
        this.users = users;
        this.passwords = passwords;
        this.tokens = tokens;
        this.validity = validity;
        this.validityRememberMe = validityRememberMe;
    }

    @Post
    @Transactional(readOnly = true)
    HttpResponse<Map<String, String>> signIn(@Valid @Body Login login) {
        User user;
        try {
            user = users.loginUser(login.username());
        } catch (LoginRefusedException e) {
            throw new BadCredentials();
        }
        if (!passwords.matches(login.password(), user.getPassword())) {
            throw new BadCredentials();
        }
        String jwt = tokens.generateToken(claims(user, login.rememberMe())).orElseThrow();
        return HttpResponse.ok(Map.of("id_token", jwt)).header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt);
    }

    /** 204 if the request carries a valid token, else 401. */
    @Get
    HttpResponse<Void> check(@Nullable Authentication authentication) {
        return HttpResponse.status(authentication == null ? HttpStatus.UNAUTHORIZED : HttpStatus.NO_CONTENT);
    }

    /** The Spring Boot app's claims, in its order; {@code FACTOR_PASSWORD} as Spring Security 7 adds it. */
    private Map<String, Object> claims(User user, boolean rememberMe) {
        long now = Instant.now().getEpochSecond();
        String auth = Stream.concat(user.getAuthorities().stream().map(Authority::getName).sorted(), Stream.of("FACTOR_PASSWORD")).collect(
            Collectors.joining(" ")
        );
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("sub", user.getLogin());
        claims.put("exp", now + (rememberMe ? validityRememberMe : validity));
        claims.put("auth", auth);
        claims.put("iat", now);
        claims.put("userId", user.getId());
        return claims;
    }
}
