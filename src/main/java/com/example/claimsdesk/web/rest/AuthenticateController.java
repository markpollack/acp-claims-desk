package com.example.claimsdesk.web.rest;

import static com.example.claimsdesk.security.SecurityUtils.AUTHORITIES_CLAIM;
import static com.example.claimsdesk.security.SecurityUtils.JWT_ALGORITHM;
import static com.example.claimsdesk.security.SecurityUtils.USER_ID_CLAIM;

import com.example.claimsdesk.core.ClaimsDeskCore;
import com.example.claimsdesk.core.domain.Authority;
import com.example.claimsdesk.core.domain.User;
import com.example.claimsdesk.core.users.LoginRefusedException;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.security.Principal;
import java.time.Instant;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Sign-in: {@code POST /api/authenticate} answers the HTTP contract's JWT (HS512, {@code sub}, {@code auth},
 * {@code userId}) for a login and password; {@code GET /api/authenticate} says whether the request's token is valid.
 * Who may sign in, and the password, are the core's ({@code UserService.signIn}).
 */
@RestController
@RequestMapping("/api/authenticate")
public class AuthenticateController {

    /** {@code rememberMe} may be left out (Jackson 3 refuses a missing primitive). */
    public record Login(@NotNull @Size(min = 1, max = 254) String username, @NotNull @Size(min = 4, max = 100) String password, Boolean rememberMe) {}

    public record Token(@JsonProperty("id_token") String idToken) {}

    private final ClaimsDeskCore core;
    private final JwtEncoder jwtEncoder;
    private final long validity;
    private final long validityRememberMe;

    public AuthenticateController(
        ClaimsDeskCore core,
        JwtEncoder jwtEncoder,
        @Value("${claims-desk.jwt.token-validity-in-seconds}") long validity,
        @Value("${claims-desk.jwt.token-validity-in-seconds-for-remember-me}") long validityRememberMe
    ) {
        this.core = core;
        this.jwtEncoder = jwtEncoder;
        this.validity = validity;
        this.validityRememberMe = validityRememberMe;
    }

    @PostMapping
    @Transactional(readOnly = true)
    public ResponseEntity<Token> authorize(@Valid @RequestBody Login login) {
        User user;
        try {
            user = core.userService().signIn(login.username(), login.password());
        } catch (LoginRefusedException e) {
            throw new BadCredentialsException("Bad credentials");
        }
        Instant now = Instant.now();
        JwtClaimsSet claims = JwtClaimsSet.builder()
            .issuedAt(now)
            .expiresAt(now.plusSeconds(Boolean.TRUE.equals(login.rememberMe()) ? validityRememberMe : validity))
            .subject(user.getLogin())
            .claim(AUTHORITIES_CLAIM, user.getAuthorities().stream().map(Authority::getName).sorted().collect(Collectors.joining(" ")))
            .claim(USER_ID_CLAIM, user.getId())
            .build();
        String jwt = jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(JWT_ALGORITHM).build(), claims)).getTokenValue();
        var headers = new HttpHeaders();
        headers.setBearerAuth(jwt);
        return new ResponseEntity<>(new Token(jwt), headers, HttpStatus.OK);
    }

    /** 204 if the request carries a valid token, else 401. */
    @GetMapping
    public ResponseEntity<Void> isAuthenticated(Principal principal) {
        return ResponseEntity.status(principal == null ? HttpStatus.UNAUTHORIZED : HttpStatus.NO_CONTENT).build();
    }
}
