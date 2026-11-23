package com.example.claimsdesk.web.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.claimsdesk.IntegrationTest;
import com.example.claimsdesk.domain.Claim;
import com.example.claimsdesk.domain.Policy;
import com.example.claimsdesk.domain.PolicyHolder;
import com.example.claimsdesk.domain.User;
import com.example.claimsdesk.repository.ConversationRepository;
import com.example.claimsdesk.security.AuthoritiesConstants;
import jakarta.persistence.EntityManager;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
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
 * The chat endpoint end to end: REST and server-sent events, the in-process ACP client, the agent class, and the
 * fake agent CLI over stdio in place of Claude Code.
 */
@IntegrationTest
@AutoConfigureMockMvc
class ClaimChatResourceIT {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private EntityManager em;

    @Autowired
    private TransactionTemplate tx;

    @Autowired
    private ConversationRepository conversationRepository;

    private User adjuster;
    private Claim claim;
    private final List<Object> created = new ArrayList<>();

    @BeforeEach
    void claimAssignedToAnAdjuster() {
        tx.executeWithoutResult(status -> {
            PolicyHolder holder = PolicyHolderResourceIT.createEntity().email("chat-" + UUID.randomUUID() + "@example.com");
            em.persist(holder);
            Policy policy = PolicyResourceIT.createEntity(em)
                .policyNumber("CHAT-" + UUID.randomUUID())
                .policyHolder(holder);
            em.persist(policy);
            adjuster = UserResourceIT.createEntity();
            em.persist(adjuster);
            claim = ClaimResourceIT.createEntity(em).claimNumber("CLM-2026-0001").policy(policy).assignedAdjuster(adjuster);
            em.persist(claim);
            created.addAll(List.of(claim, adjuster, policy, holder));
        });
    }

    @AfterEach
    void cleanup() throws Exception {
        mvc.perform(delete(url("")).with(adjuster())).andExpect(status().isNoContent());
        tx.executeWithoutResult(status -> {
            conversationRepository
                .findAll()
                .stream()
                .filter(c -> c.getClaim().getId().equals(claim.getId()))
                .forEach(conversationRepository::delete);
            created.forEach(entity -> em.remove(em.merge(entity)));
        });
    }

    @Test
    void theAssignedAdjusterAsksAndTheAnswerStreamsBack() throws Exception {
        mvc.perform(post(url("")).with(adjuster())).andExpect(status().isOk());
        MvcResult stream = mvc
            .perform(get(url("/events")).with(adjuster()).accept(MediaType.TEXT_EVENT_STREAM))
            .andExpect(request().asyncStarted())
            .andReturn();

        mvc.perform(
            post(url("/messages")).with(adjuster()).contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"Is this covered?\"}")
        ).andExpect(status().isAccepted());

        waitForEndOfTurn(stream);
        String events = stream.getResponse().getContentAsString();
        assertThat(events)
            .contains("event:said")
            .contains("\"login\":\"" + adjuster.getLogin() + "\"")
            .contains("Is this covered?");
        assertThat(events).contains("event:message").contains("Files: 01-intake-note.md").contains("homeguard-policy-wording.md");
        assertThat(events).contains("\"stopReason\":\"end_turn\"");
        assertThat(conversationRepository.findAll()).anyMatch(
            c -> c.getClaim().getId().equals(claim.getId()) && c.getAcpSessionId() != null
        );
    }

    @Test
    void aPermissionRequestIsRejectedAndShownInTheConversation() throws Exception {
        mvc.perform(post(url("")).with(adjuster())).andExpect(status().isOk());
        MvcResult stream = mvc
            .perform(get(url("/events")).with(adjuster()))
            .andExpect(request().asyncStarted())
            .andReturn();

        mvc.perform(
            post(url("/messages")).with(adjuster()).contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"Ask permission\"}")
        ).andExpect(status().isAccepted());

        waitForEndOfTurn(stream);
        assertThat(stream.getResponse().getContentAsString()).contains("event:permission").contains("Permission refused.");
    }

    @Test
    void anotherAdjusterIsRefusedBeforeAnythingReachesTheAgent() throws Exception {
        RequestPostProcessor other = user("someone-else").authorities(() -> AuthoritiesConstants.ADJUSTER);
        mvc.perform(post(url("")).with(other)).andExpect(status().isForbidden());
        mvc.perform(post(url("/messages")).with(other).contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"Hi\"}")).andExpect(
            status().isForbidden()
        );
    }

    @Test
    void aMessageNeedsAnOpenConversation() throws Exception {
        mvc.perform(post(url("/messages")).with(adjuster()).contentType(MediaType.APPLICATION_JSON).content("{\"text\":\"Hi\"}")).andExpect(
            status().isNotFound()
        );
    }

    private static void waitForEndOfTurn(MvcResult stream) throws Exception {
        long deadline = System.nanoTime() + Duration.ofSeconds(30).toNanos();
        while (!stream.getResponse().getContentAsString().contains("event:done")) {
            assertThat(System.nanoTime()).as("the end of the turn, within 30 seconds").isLessThan(deadline);
            Thread.sleep(50);
        }
    }

    private RequestPostProcessor adjuster() {
        return user(adjuster.getLogin()).authorities(() -> AuthoritiesConstants.ADJUSTER, () -> AuthoritiesConstants.USER);
    }

    private String url(String path) {
        return "/api/claims/" + claim.getId() + "/conversation" + path;
    }
}
