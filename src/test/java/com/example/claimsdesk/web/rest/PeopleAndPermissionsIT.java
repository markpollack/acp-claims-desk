package com.example.claimsdesk.web.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.claimsdesk.IntegrationTest;
import com.example.claimsdesk.domain.Claim;
import com.example.claimsdesk.domain.ClaimNote;
import com.example.claimsdesk.domain.Conversation;
import com.example.claimsdesk.domain.Coverage;
import com.example.claimsdesk.domain.Evidence;
import com.example.claimsdesk.domain.Policy;
import com.example.claimsdesk.domain.PolicyHolder;
import com.example.claimsdesk.domain.User;
import com.example.claimsdesk.domain.enumeration.ClaimStatus;
import com.example.claimsdesk.domain.enumeration.EvidenceKind;
import com.example.claimsdesk.domain.enumeration.NoteKind;
import com.example.claimsdesk.domain.enumeration.Peril;
import com.example.claimsdesk.domain.enumeration.PolicyStatus;
import com.example.claimsdesk.repository.ConversationRepository;
import com.example.claimsdesk.security.AuthoritiesConstants;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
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
 * People and permissions, end to end: REST and server-sent events, the in-process ACP client, the agent class, and
 * the fake agent CLI over stdio in place of Claude Code. Bob (adjuster) has CLM-2026-0001 and CLM-2026-0005, doug
 * (adjuster) has CLM-2026-0002, alice is the supervisor.
 */
@IntegrationTest
@AutoConfigureMockMvc
class PeopleAndPermissionsIT {

    private static final List<String> CLAIMS = List.of("CLM-2026-0001", "CLM-2026-0002", "CLM-2026-0005");
    private static final List<String> POLICIES = List.of("HG-204871", "HG-311502", "HG-402117");
    private static final List<String> PEOPLE = List.of("bob", "doug", "alice");

    @Autowired
    private MockMvc mvc;

    @Autowired
    private EntityManager em;

    @Autowired
    private TransactionTemplate tx;

    @Autowired
    private ConversationRepository conversationRepository;

    private Claim water;
    private Claim laundry;
    private Claim fire;
    private Evidence laundryInvoice;

    @BeforeEach
    void sampleClaims() {
        removeSampleClaims();
        tx.executeWithoutResult(status -> {
            User bob = person("bob");
            User doug = person("doug");
            person("alice");
            water = claim("CLM-2026-0001", policy("HG-204871", "Priya Raman"), Peril.WATER, "6705.00", bob);
            laundry = claim("CLM-2026-0002", policy("HG-311502", "Tom Okafor"), Peril.WATER, "4200.00", doug);
            fire = claim("CLM-2026-0005", policy("HG-402117", "Grace Lin"), Peril.FIRE, "38500.00", bob);
            laundryInvoice = new Evidence()
                .kind(EvidenceKind.INVOICE)
                .fileName("invoice.md")
                .uploadedAt(Instant.parse("2026-10-27T09:00:00Z"))
                .claim(laundry);
            em.persist(laundryInvoice);
        });
    }

    @AfterEach
    void removeSampleClaims() {
        for (Claim claim : new Claim[] { water, laundry, fire }) {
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
            query("select e from Evidence e where e.claim.claimNumber in :keys", Evidence.class, CLAIMS).forEach(em::remove);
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

    // 1. The logged-in user reaches the right claim and its conversation.

    @Test
    void eachPersonReachesOnlyTheClaimsTheyMaySee() throws Exception {
        mvc.perform(get("/api/claims").with(bob()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[*].claimNumber").value(org.hamcrest.Matchers.hasItems("CLM-2026-0001", "CLM-2026-0005")))
            .andExpect(jsonPath("$[*].claimNumber").value(org.hamcrest.Matchers.not(org.hamcrest.Matchers.hasItem("CLM-2026-0002"))))
            .andExpect(jsonPath("$[0].assignedAdjuster.email").doesNotExist());
        mvc.perform(get("/api/claims/" + laundry.getId()).with(bob())).andExpect(status().isForbidden());
        mvc.perform(get("/api/claims/" + fire.getId()).with(alice())).andExpect(status().isOk());
        mvc.perform(get("/api/claims").with(admin())).andExpect(status().isForbidden());

        mvc.perform(post(chat(fire, "")).with(doug())).andExpect(status().isForbidden());
        mvc.perform(post(chat(fire, "/messages")).with(doug()).contentType(MediaType.APPLICATION_JSON).content(text("Hi"))).andExpect(
            status().isForbidden()
        );
        mvc.perform(post(chat(fire, "/messages")).with(bob()).contentType(MediaType.APPLICATION_JSON).content(text("Hi"))).andExpect(
            status().isNotFound()
        );
    }

    @Test
    void bobCannotReadDougsEvidenceThroughTheGeneratedApi() throws Exception {
        mvc.perform(get("/api/evidences/" + laundryInvoice.getId()).with(bob())).andExpect(status().isForbidden());
        mvc.perform(get("/api/evidences").with(bob())).andExpect(status().isForbidden());
        mvc.perform(get("/api/evidences/" + laundryInvoice.getId()).with(alice())).andExpect(status().isOk());
    }

    // 2. Bob and alice share a conversation, each message with its own identity.

    @Test
    void bobAndAliceShareAConversationAndEachMessageCarriesItsOwnSender() throws Exception {
        mvc.perform(post(chat(fire, "")).with(bob())).andExpect(status().isOk());
        mvc.perform(post(chat(fire, "")).with(alice())).andExpect(status().isOk());
        MvcResult stream = stream(fire, alice());

        send(fire, bob(), "Is this covered?");
        send(fire, alice(), "What is the amount after the deductible?");

        String events = waitFor(stream, "Sender: alice.");
        assertThat(events).containsSubsequence(
            "\"login\":\"bob\"",
            "Is this covered?",
            "Sender: bob.",
            "\"login\":\"alice\"",
            "What is the amount",
            "Sender: alice."
        );
        assertThat(events).contains("policy-schedule.md");
        Conversation conversation = tx.execute(status ->
            conversationRepository
                .findAllWithEagerRelationships()
                .stream()
                .filter(c -> c.getClaim().getId().equals(fire.getId()))
                .findFirst()
                .orElseThrow()
        );
        assertThat(conversation.getParticipants()).extracting(User::getLogin).containsExactlyInAnyOrder("bob", "alice");
    }

    // 3. A permission request reaches the people in the conversation, and one of them answers it.

    @Test
    void theDraftWriteIsAskedInTheConversationAndOnePersonWhoMaySeeTheClaimAnswersIt() throws Exception {
        mvc.perform(post(chat(fire, "")).with(bob())).andExpect(status().isOk());
        MvcResult stream = stream(fire, bob());

        send(fire, bob(), "Draft the decision: write decision-draft.md");
        String id = pendingRequest(waitFor(stream, "\"status\":\"pending\""));

        mvc.perform(
            post(chat(fire, "/permissions/" + id))
                .with(doug())
                .contentType(MediaType.APPLICATION_JSON)
                .content(allow())
        ).andExpect(status().isForbidden());
        mvc.perform(
            post(chat(water, "/permissions/" + id))
                .with(bob())
                .contentType(MediaType.APPLICATION_JSON)
                .content(allow())
        ).andExpect(status().isConflict());
        mvc.perform(
            post(chat(fire, "/permissions/" + id))
                .with(bob())
                .contentType(MediaType.APPLICATION_JSON)
                .content(allow())
        ).andExpect(status().isNoContent());
        mvc.perform(
            post(chat(fire, "/permissions/" + id))
                .with(alice())
                .contentType(MediaType.APPLICATION_JSON)
                .content(allow())
        ).andExpect(status().isConflict());

        String events = waitFor(stream, "event:done");
        assertThat(events).contains("\"status\":\"allowed\"").contains("\"by\":\"bob\"").contains("Write once by bob.");
        assertThat(events).contains("event:note");
    }

    @Test
    void aWriteToAnythingButTheDraftIsRefusedByTheServerWhateverAnyoneAnswers() throws Exception {
        mvc.perform(post(chat(water, "")).with(bob())).andExpect(status().isOk());
        MvcResult stream = stream(water, bob());

        send(water, bob(), "write homeguard-policy-wording.md");

        String events = waitFor(stream, "event:done");
        assertThat(events).contains("\"status\":\"refused\"").contains("Write reject by nobody.").doesNotContain("\"status\":\"pending\"");
        mvc.perform(
            post(chat(water, "/permissions/any-id")).with(bob()).contentType(MediaType.APPLICATION_JSON).content(allow())
        ).andExpect(status().isConflict());
        Path wording = Path.of(workingDirectory(water)).resolve("homeguard-policy-wording.md");
        assertThat(Files.readString(wording)).startsWith("# HomeGuard Home Insurance: Policy Wording");
    }

    // 4. Accepting a draft write is not approving the claim.

    @Test
    void theAllowedDraftJoinsTheTimelineButOnlyThePersonWithTheAuthorityApproves() throws Exception {
        mvc.perform(post(chat(fire, "")).with(bob())).andExpect(status().isOk());
        MvcResult stream = stream(fire, bob());
        send(fire, bob(), "write decision-draft.md");
        String id = pendingRequest(waitFor(stream, "\"status\":\"pending\""));
        mvc.perform(
            post(chat(fire, "/permissions/" + id))
                .with(bob())
                .contentType(MediaType.APPLICATION_JSON)
                .content(allow())
        );
        waitFor(stream, "event:note");

        mvc.perform(get("/api/claims/" + fire.getId() + "/timeline").with(bob()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].kind").value(NoteKind.AGENT_SUMMARY.name()))
            .andExpect(jsonPath("$[0].author").value("agent, write allowed by bob"))
            .andExpect(jsonPath("$[0].body").value(org.hamcrest.Matchers.startsWith("Draft decision")));
        mvc.perform(get("/api/claims/" + fire.getId()).with(bob())).andExpect(jsonPath("$.status").value("IN_REVIEW"));

        mvc.perform(approve(fire, "37500", bob())).andExpect(status().isForbidden());
        mvc.perform(get("/api/claims/" + fire.getId()).with(bob())).andExpect(jsonPath("$.status").value("IN_REVIEW"));
        mvc.perform(approve(fire, "38500", alice())).andExpect(status().isBadRequest());
        mvc.perform(approve(fire, "37500", alice()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("APPROVED"))
            .andExpect(jsonPath("$.amountApproved").value(37500));
        mvc.perform(approve(water, "5705", bob())).andExpect(status().isOk());
    }

    @Test
    void theAmountIsCheckedAgainstWhatThePolicyPaysNotAgainstWhatIsProposed() throws Exception {
        // $6,705 claimed, less the $1,000 deductible: $5,705 at most, whoever approves.
        mvc.perform(approve(water, "6705", bob())).andExpect(status().isBadRequest());
        mvc.perform(approve(water, "5706", alice())).andExpect(status().isBadRequest());
        mvc.perform(get("/api/claims/" + water.getId()).with(bob())).andExpect(jsonPath("$.status").value("IN_REVIEW"));
        mvc.perform(approve(water, "5705", bob()))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.amountApproved").value(5705));
    }

    @Test
    void aPerilThePolicyDoesNotCoverCannotBeApprovedForAnything() throws Exception {
        tx.executeWithoutResult(status ->
            query("select c from Coverage c where c.policy.policyNumber in :keys", Coverage.class, List.of("HG-402117")).forEach(em::remove)
        );
        mvc.perform(approve(fire, "1", alice())).andExpect(status().isBadRequest());
    }

    @Test
    void editingTheClaimCannotRecordADecisionEvenForTheSupervisor() throws Exception {
        String approved = "{\"id\":" + fire.getId() + ",\"status\":\"APPROVED\",\"amountApproved\":1000000}";
        mvc.perform(
            patch("/api/claims/" + fire.getId())
                .with(alice())
                .contentType("application/merge-patch+json")
                .content(approved)
        ).andExpect(status().isForbidden());
        String amountOnly = "{\"id\":" + fire.getId() + ",\"amountApproved\":37500}";
        mvc.perform(
            patch("/api/claims/" + fire.getId())
                .with(alice())
                .contentType("application/merge-patch+json")
                .content(amountOnly)
        ).andExpect(status().isForbidden());
        mvc.perform(get("/api/claims/" + fire.getId()).with(alice()))
            .andExpect(jsonPath("$.status").value("IN_REVIEW"))
            .andExpect(jsonPath("$.amountApproved").doesNotExist());
    }

    private MvcResult stream(Claim claim, RequestPostProcessor person) throws Exception {
        return mvc
            .perform(get(chat(claim, "/events")).with(person).accept(MediaType.TEXT_EVENT_STREAM))
            .andExpect(request().asyncStarted())
            .andReturn();
    }

    private void send(Claim claim, RequestPostProcessor person, String message) throws Exception {
        mvc.perform(post(chat(claim, "/messages")).with(person).contentType(MediaType.APPLICATION_JSON).content(text(message))).andExpect(
            status().isAccepted()
        );
    }

    private static org.springframework.test.web.servlet.RequestBuilder approve(Claim claim, String amount, RequestPostProcessor person) {
        return post("/api/claims/" + claim.getId() + "/approval")
            .with(person)
            .contentType(MediaType.APPLICATION_JSON)
            .content("{\"amount\":" + amount + "}");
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

    private String workingDirectory(Claim claim) {
        return conversationRepository
            .findAll()
            .stream()
            .filter(c -> c.getClaim().getId().equals(claim.getId()))
            .findFirst()
            .orElseThrow()
            .getWorkingDirectory();
    }

    private static String chat(Claim claim, String path) {
        return "/api/claims/" + claim.getId() + "/conversation" + path;
    }

    private static String text(String message) {
        return "{\"text\":\"" + message + "\"}";
    }

    private static String allow() {
        return "{\"allow\":true}";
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

    private Claim claim(String number, Policy policy, Peril peril, String claimed, User adjuster) {
        Claim claim = new Claim()
            .claimNumber(number)
            .status(ClaimStatus.IN_REVIEW)
            .peril(peril)
            .lossDate(LocalDate.of(2026, 10, 26))
            .reportedDate(LocalDate.of(2026, 10, 27))
            .description("Sample claim")
            .amountClaimed(new BigDecimal(claimed))
            .policy(policy)
            .assignedAdjuster(adjuster);
        em.persist(claim);
        em.persist(
            new Coverage()
                .peril(peril)
                .coverageLimit(new BigDecimal(peril == Peril.FIRE ? "150000.00" : "25000.00"))
                .policy(policy)
        );
        return claim;
    }

    private <T> List<T> query(String jpql, Class<T> type, List<String> keys) {
        return em.createQuery(jpql, type).setParameter("keys", keys).getResultList();
    }
}
