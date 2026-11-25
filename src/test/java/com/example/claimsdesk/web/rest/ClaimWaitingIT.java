package com.example.claimsdesk.web.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.claimsdesk.IntegrationTest;
import com.example.claimsdesk.core.AuthoritiesConstants;
import com.example.claimsdesk.core.domain.Claim;
import com.example.claimsdesk.core.domain.ClaimNote;
import com.example.claimsdesk.core.domain.Conversation;
import com.example.claimsdesk.core.domain.Coverage;
import com.example.claimsdesk.core.domain.Policy;
import com.example.claimsdesk.core.domain.PolicyHolder;
import com.example.claimsdesk.core.domain.User;
import com.example.claimsdesk.core.domain.enumeration.ClaimStatus;
import com.example.claimsdesk.core.domain.enumeration.Peril;
import com.example.claimsdesk.core.domain.enumeration.PolicyStatus;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * What is waiting on the home page: {@code GET /api/claims/waiting} lists the claims the caller may see whose
 * conversation has an unanswered permission request, scoped like {@code GET /api/claims}. Bob (adjuster) has
 * CLM-2026-0005, doug (adjuster) has CLM-2026-0002, alice is the supervisor. The fake agent CLI asks to write the
 * decision draft.
 */
@IntegrationTest
@AutoConfigureMockMvc
class ClaimWaitingIT {

    private static final List<String> CLAIMS = List.of("CLM-2026-0005", "CLM-2026-0002");
    private static final List<String> POLICIES = List.of("HG-402117", "HG-311502");
    private static final List<String> PEOPLE = List.of("bob", "doug", "alice");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private EntityManager em;

    @Autowired
    private TransactionTemplate tx;

    private Claim bobs;
    private Claim dougs;

    @BeforeEach
    void sampleClaims() {
        removeSampleClaims();
        tx.executeWithoutResult(status -> {
            User bob = person("bob");
            User doug = person("doug");
            person("alice");
            bobs = claim("CLM-2026-0005", policy("HG-402117", "Grace Lin"), bob);
            dougs = claim("CLM-2026-0002", policy("HG-311502", "Tom Okafor"), doug);
        });
    }

    @AfterEach
    void removeSampleClaims() {
        for (Claim claim : new Claim[] { bobs, dougs }) {
            if (claim != null) {
                try {
                    mvc.perform(delete(chat(claim, "")).with(alice()));
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }
        }
        tx.executeWithoutResult(status -> {
            query("select n from ClaimNote n where n.claim.claimNumber in :keys", ClaimNote.class, CLAIMS).forEach(em::remove);
            query("select c from Conversation c where c.claim.claimNumber in :keys", Conversation.class, CLAIMS).forEach(em::remove);
            query("select c from Claim c where c.claimNumber in :keys", Claim.class, CLAIMS).forEach(em::remove);
            query("select c from Coverage c where c.policy.policyNumber in :keys", Coverage.class, POLICIES).forEach(em::remove);
            query("select p from Policy p where p.policyNumber in :keys", Policy.class, POLICIES).forEach(policy -> {
                PolicyHolder holder = policy.getPolicyHolder();
                em.remove(policy);
                em.remove(holder);
            });
            query("select u from User u where u.login in :keys", User.class, PEOPLE).forEach(em::remove);
        });
    }

    @Test
    void nothingIsWaitingBeforeTheAgentAsks() throws Exception {
        mvc.perform(get("/api/claims/waiting").with(bob())).andExpect(status().isOk()).andExpect(jsonPath("$").value(empty()));
    }

    @Test
    void theClaimsListNamesEachClaimsPolicyholder() throws Exception {
        mvc.perform(get("/api/claims").with(bob()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.claimNumber == 'CLM-2026-0005')].policy.policyHolder.name").value("Grace Lin"))
            .andExpect(jsonPath("$[*].claimNumber").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.hasItem("CLM-2026-0002"))));
    }

    @Test
    void bobSeesHisClaimWaitingAndDougDoesNotSeeBobs() throws Exception {
        mvc.perform(post(chat(bobs, "")).with(bob())).andExpect(status().isOk());
        MvcResult stream = stream(bobs, bob());
        send(bobs, bob(), "Draft the decision: write decision-draft.md");
        String id = pendingRequest(waitFor(stream, "\"status\":\"pending\""));

        mvc.perform(get("/api/claims/waiting").with(bob()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(1)))
            .andExpect(jsonPath("$[0].claimId").value(bobs.getId()))
            .andExpect(jsonPath("$[0].claimNumber").value("CLM-2026-0005"));
        mvc.perform(get("/api/claims/waiting").with(alice()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].claimNumber").value(org.hamcrest.Matchers.hasItem("CLM-2026-0005")));
        mvc.perform(get("/api/claims/waiting").with(doug())).andExpect(status().isOk()).andExpect(jsonPath("$").value(empty()));
        mvc.perform(get("/api/claims/waiting").with(admin())).andExpect(status().isForbidden());

        mvc.perform(
            post(chat(bobs, "/permissions/" + id))
                .with(bob())
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"allow\":false}")
        ).andExpect(status().isNoContent());
        waitFor(stream, "event:done");
        mvc.perform(get("/api/claims/waiting").with(bob())).andExpect(status().isOk()).andExpect(jsonPath("$").value(empty()));
    }

    private MvcResult stream(Claim claim, RequestPostProcessor person) throws Exception {
        return mvc
            .perform(get(chat(claim, "/events")).with(person).accept(MediaType.TEXT_EVENT_STREAM))
            .andExpect(request().asyncStarted())
            .andReturn();
    }

    private void send(Claim claim, RequestPostProcessor person, String message) throws Exception {
        mvc.perform(
            post(chat(claim, "/messages"))
                .with(person)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"text\":\"@agent " + message + "\"}")
        ).andExpect(status().isAccepted());
    }

    private static String waitFor(MvcResult stream, String text) throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (!stream.getResponse().getContentAsString().contains(text)) {
            assertThat(System.nanoTime()).as("%s on the stream, within 30 seconds", text).isLessThan(deadline);
            Thread.sleep(50);
        }
        return stream.getResponse().getContentAsString();
    }

    private static String pendingRequest(String events) {
        Matcher pending = Pattern.compile("\"id\"\\s*:\\s*\"([0-9a-f-]{36})\"").matcher(events);
        assertThat(pending.find()).as("a pending request with an id").isTrue();
        return pending.group(1);
    }

    private static String chat(Claim claim, String path) {
        return "/api/claims/" + claim.getId() + "/conversation" + path;
    }

    private static RequestPostProcessor bob() {
        return user("bob").authorities(() -> AuthoritiesConstants.ADJUSTER, () -> AuthoritiesConstants.USER);
    }

    private static RequestPostProcessor doug() {
        return user("doug").authorities(() -> AuthoritiesConstants.ADJUSTER, () -> AuthoritiesConstants.USER);
    }

    private static RequestPostProcessor alice() {
        return user("alice").authorities(() -> AuthoritiesConstants.SUPERVISOR, () -> AuthoritiesConstants.USER);
    }

    private static RequestPostProcessor admin() {
        return user("admin").authorities(() -> AuthoritiesConstants.ADMIN, () -> AuthoritiesConstants.USER);
    }

    private User person(String login) {
        User user = UserResourceIT.createEntity();
        user.setLogin(login);
        user.setEmail(login + "@example.com");
        em.persist(user);
        return user;
    }

    private Policy policy(String number, String holderName) {
        PolicyHolder holder = new PolicyHolder().name(holderName).email(number + "@example.com");
        em.persist(holder);
        Policy policy = new Policy()
            .policyNumber(number)
            .status(PolicyStatus.ACTIVE)
            .startDate(LocalDate.of(2026, 1, 1))
            .endDate(LocalDate.of(2027, 1, 1))
            .deductible(new BigDecimal("1000.00"))
            .wordingFile("homeguard-policy-wording.md")
            .policyHolder(holder);
        em.persist(policy);
        return policy;
    }

    private Claim claim(String number, Policy policy, User adjuster) {
        Claim claim = new Claim()
            .claimNumber(number)
            .status(ClaimStatus.IN_REVIEW)
            .peril(Peril.FIRE)
            .lossDate(LocalDate.of(2026, 11, 8))
            .reportedDate(LocalDate.of(2026, 11, 9))
            .description("Sample claim")
            .amountClaimed(new BigDecimal("38500.00"))
            .policy(policy)
            .assignedAdjuster(adjuster);
        em.persist(claim);
        em.persist(new Coverage().peril(Peril.FIRE).coverageLimit(new BigDecimal("150000.00")).policy(policy));
        return claim;
    }

    private <T> List<T> query(String jpql, Class<T> type, List<String> keys) {
        return em.createQuery(jpql, type).setParameter("keys", keys).getResultList();
    }
}
