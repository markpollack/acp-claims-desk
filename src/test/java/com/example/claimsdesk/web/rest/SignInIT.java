package com.example.claimsdesk.web.rest;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.claimsdesk.IntegrationTest;
import com.example.claimsdesk.core.domain.Authority;
import com.example.claimsdesk.core.domain.User;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.support.TransactionTemplate;

/** Sign-in and the JWT, the account, and the route rules' bodiless refusals, with real tokens. */
@IntegrationTest
@AutoConfigureMockMvc
class SignInIT {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private EntityManager em;

    @Autowired
    private TransactionTemplate tx;

    @BeforeEach
    void bob() {
        tx.executeWithoutResult(status -> {
            User bob = new User();
            bob.setLogin("bob");
            bob.setFirstName("Bob");
            bob.setEmail("bob@example.com");
            bob.setPassword(new BCryptPasswordEncoder().encode("password"));
            bob.setActivated(true);
            bob.getAuthorities().add(em.find(Authority.class, "ROLE_ADJUSTER"));
            bob.getAuthorities().add(em.find(Authority.class, "ROLE_USER"));
            em.persist(bob);
        });
    }

    @AfterEach
    void noBob() {
        tx.executeWithoutResult(status ->
            em.createQuery("select u from User u where u.login = 'bob'", User.class).getResultList().forEach(em::remove)
        );
    }

    @Test
    void bobSignsInAndHisTokenNamesHimAndHisRoles() throws Exception {
        String token = signIn("bob", "password");
        mvc.perform(get("/api/authenticate").header(HttpHeaders.AUTHORIZATION, token)).andExpect(status().isNoContent());
        mvc.perform(get("/api/account").header(HttpHeaders.AUTHORIZATION, token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.login").value("bob"))
            .andExpect(jsonPath("$.authorities").value(org.hamcrest.Matchers.containsInAnyOrder("ROLE_ADJUSTER", "ROLE_USER")));
    }

    @Test
    void rememberMeMayBeLeftOut() throws Exception {
        mvc.perform(post("/api/authenticate").contentType(MediaType.APPLICATION_JSON).content("{\"username\":\"bob\",\"password\":\"password\"}"))
            .andExpect(status().isOk());
    }

    @Test
    void aWrongPasswordIsRefused() throws Exception {
        mvc.perform(post("/api/authenticate").contentType(MediaType.APPLICATION_JSON).content(login("bob", "wrong")))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.detail").value("Bad credentials"));
    }

    @Test
    void withoutATokenOrWithABadOneNothingIsAnswered() throws Exception {
        mvc.perform(get("/api/authenticate")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/account")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/account").header(HttpHeaders.AUTHORIZATION, signIn("bob", "password") + "x")).andExpect(status().isUnauthorized());
    }

    @Test
    void aSignedInPersonWhoIsNeitherAdjusterNorSupervisorReachesNoClaim() throws Exception {
        String token = signIn("user", "user");
        mvc.perform(get("/api/claims").header(HttpHeaders.AUTHORIZATION, token)).andExpect(status().isForbidden());
        mvc.perform(get("/api/me/events").header(HttpHeaders.AUTHORIZATION, token)).andExpect(status().isForbidden());
    }

    private String signIn(String username, String password) throws Exception {
        return mvc
            .perform(post("/api/authenticate").contentType(MediaType.APPLICATION_JSON).content(login(username, password)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.id_token").isString())
            .andExpect(header().string(HttpHeaders.AUTHORIZATION, org.hamcrest.Matchers.startsWith("Bearer ")))
            .andReturn()
            .getResponse()
            .getHeader(HttpHeaders.AUTHORIZATION);
    }

    private static String login(String username, String password) {
        return "{\"username\":\"" + username + "\",\"password\":\"" + password + "\",\"rememberMe\":false}";
    }
}
