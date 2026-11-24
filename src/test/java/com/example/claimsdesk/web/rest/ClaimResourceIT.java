package com.example.claimsdesk.web.rest;

import static com.example.claimsdesk.domain.ClaimAsserts.*;
import static com.example.claimsdesk.web.rest.TestUtil.createUpdateProxyForBean;
import static com.example.claimsdesk.web.rest.TestUtil.sameNumber;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.claimsdesk.IntegrationTest;
import com.example.claimsdesk.domain.Claim;
import com.example.claimsdesk.domain.Policy;
import com.example.claimsdesk.domain.enumeration.ClaimStatus;
import com.example.claimsdesk.domain.enumeration.Peril;
import com.example.claimsdesk.repository.ClaimRepository;
import com.example.claimsdesk.repository.UserRepository;
import com.example.claimsdesk.security.AuthoritiesConstants;
import com.example.claimsdesk.service.ClaimService;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/**
 * Integration tests for the {@link ClaimResource} REST controller.
 */
@IntegrationTest
@ExtendWith(MockitoExtension.class)
@AutoConfigureMockMvc
@WithMockUser(authorities = AuthoritiesConstants.SUPERVISOR)
class ClaimResourceIT {

    private static final String DEFAULT_CLAIM_NUMBER = "AAAAAAAAAA";
    private static final String UPDATED_CLAIM_NUMBER = "BBBBBBBBBB";

    private static final ClaimStatus DEFAULT_STATUS = ClaimStatus.SUBMITTED;
    private static final ClaimStatus UPDATED_STATUS = ClaimStatus.IN_REVIEW;

    private static final Peril DEFAULT_PERIL = Peril.WATER;
    private static final Peril UPDATED_PERIL = Peril.FIRE;

    private static final LocalDate DEFAULT_LOSS_DATE = LocalDate.ofEpochDay(0L);
    private static final LocalDate UPDATED_LOSS_DATE = LocalDate.parse("2023-12-10");

    private static final LocalDate DEFAULT_REPORTED_DATE = LocalDate.ofEpochDay(0L);
    private static final LocalDate UPDATED_REPORTED_DATE = LocalDate.parse("2023-12-10");

    private static final String DEFAULT_DESCRIPTION = "AAAAAAAAAA";
    private static final String UPDATED_DESCRIPTION = "BBBBBBBBBB";

    private static final BigDecimal DEFAULT_AMOUNT_CLAIMED = new BigDecimal(0);
    private static final BigDecimal UPDATED_AMOUNT_CLAIMED = new BigDecimal(1);

    private static final BigDecimal DEFAULT_AMOUNT_APPROVED = new BigDecimal(0);
    // Not changed by these generic writes: a decision is recorded only through the claim's approval (ClaimService).
    private static final BigDecimal UPDATED_AMOUNT_APPROVED = DEFAULT_AMOUNT_APPROVED;

    private static final String ENTITY_API_URL = "/api/claims";
    private static final String ENTITY_API_URL_ID = ENTITY_API_URL + "/{id}";

    private static final Random random = new Random();
    private static final AtomicLong longCount = new AtomicLong(random.nextInt() + 2L * Integer.MAX_VALUE);

    @Autowired
    private ObjectMapper om;

    @Autowired
    private ClaimRepository claimRepository;

    @Autowired
    private UserRepository userRepository;

    @Mock
    private ClaimRepository claimRepositoryMock;

    @Mock
    private ClaimService claimServiceMock;

    @Autowired
    private EntityManager em;

    @Autowired
    private MockMvc restClaimMockMvc;

    private Claim claim;

    private Claim insertedClaim;

    /**
     * Create an entity for this test.
     *
     * This is a static method, as tests for other entities might also need it,
     * if they test an entity which requires the current entity.
     */
    public static Claim createEntity(EntityManager em) {
        Claim claim = new Claim()
            .claimNumber(DEFAULT_CLAIM_NUMBER)
            .status(DEFAULT_STATUS)
            .peril(DEFAULT_PERIL)
            .lossDate(DEFAULT_LOSS_DATE)
            .reportedDate(DEFAULT_REPORTED_DATE)
            .description(DEFAULT_DESCRIPTION)
            .amountClaimed(DEFAULT_AMOUNT_CLAIMED)
            .amountApproved(DEFAULT_AMOUNT_APPROVED);
        // Add required entity
        Policy policy;
        if (TestUtil.findAll(em, Policy.class).isEmpty()) {
            policy = PolicyResourceIT.createEntity(em);
            em.persist(policy);
            em.flush();
        } else {
            policy = TestUtil.findAll(em, Policy.class).getFirst();
        }
        claim.setPolicy(policy);
        return claim;
    }

    /**
     * Create an updated entity for this test.
     *
     * This is a static method, as tests for other entities might also need it,
     * if they test an entity which requires the current entity.
     */
    public static Claim createUpdatedEntity(EntityManager em) {
        Claim updatedClaim = new Claim()
            .claimNumber(UPDATED_CLAIM_NUMBER)
            .status(UPDATED_STATUS)
            .peril(UPDATED_PERIL)
            .lossDate(UPDATED_LOSS_DATE)
            .reportedDate(UPDATED_REPORTED_DATE)
            .description(UPDATED_DESCRIPTION)
            .amountClaimed(UPDATED_AMOUNT_CLAIMED)
            .amountApproved(UPDATED_AMOUNT_APPROVED);
        // Add required entity
        Policy policy;
        if (TestUtil.findAll(em, Policy.class).isEmpty()) {
            policy = PolicyResourceIT.createUpdatedEntity(em);
            em.persist(policy);
            em.flush();
        } else {
            policy = TestUtil.findAll(em, Policy.class).getFirst();
        }
        updatedClaim.setPolicy(policy);
        return updatedClaim;
    }

    @BeforeEach
    void initTest() {
        claim = createEntity(em);
    }

    @AfterEach
    void cleanup() {
        if (insertedClaim != null) {
            claimRepository.delete(insertedClaim);
            insertedClaim = null;
        }
    }

    @Test
    @Transactional
    void createClaim() throws Exception {
        long databaseSizeBeforeCreate = getRepositoryCount();
        // Create the Claim
        var returnedClaim = om.readValue(
            restClaimMockMvc
                .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(claim)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString(),
            Claim.class
        );

        // Validate the Claim in the database
        assertIncrementedRepositoryCount(databaseSizeBeforeCreate);
        assertClaimUpdatableFieldsEquals(returnedClaim, getPersistedClaim(returnedClaim));

        insertedClaim = returnedClaim;
    }

    @Test
    @Transactional
    void createClaimWithExistingId() throws Exception {
        // Create the Claim with an existing ID
        claim.setId(1L);

        long databaseSizeBeforeCreate = getRepositoryCount();

        // An entity with an existing ID cannot be created, so this API call must fail
        restClaimMockMvc
            .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(claim)))
            .andExpect(status().isBadRequest());

        // Validate the Claim in the database
        assertSameRepositoryCount(databaseSizeBeforeCreate);
    }

    @Test
    @Transactional
    void checkClaimNumberIsRequired() throws Exception {
        long databaseSizeBeforeTest = getRepositoryCount();
        // set the field null
        claim.setClaimNumber(null);

        // Create the Claim, which fails.

        restClaimMockMvc
            .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(claim)))
            .andExpect(status().isBadRequest());

        assertSameRepositoryCount(databaseSizeBeforeTest);
    }

    @Test
    @Transactional
    void checkStatusIsRequired() throws Exception {
        long databaseSizeBeforeTest = getRepositoryCount();
        // set the field null
        claim.setStatus(null);

        // Create the Claim, which fails.

        restClaimMockMvc
            .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(claim)))
            .andExpect(status().isBadRequest());

        assertSameRepositoryCount(databaseSizeBeforeTest);
    }

    @Test
    @Transactional
    void checkPerilIsRequired() throws Exception {
        long databaseSizeBeforeTest = getRepositoryCount();
        // set the field null
        claim.setPeril(null);

        // Create the Claim, which fails.

        restClaimMockMvc
            .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(claim)))
            .andExpect(status().isBadRequest());

        assertSameRepositoryCount(databaseSizeBeforeTest);
    }

    @Test
    @Transactional
    void checkLossDateIsRequired() throws Exception {
        long databaseSizeBeforeTest = getRepositoryCount();
        // set the field null
        claim.setLossDate(null);

        // Create the Claim, which fails.

        restClaimMockMvc
            .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(claim)))
            .andExpect(status().isBadRequest());

        assertSameRepositoryCount(databaseSizeBeforeTest);
    }

    @Test
    @Transactional
    void checkReportedDateIsRequired() throws Exception {
        long databaseSizeBeforeTest = getRepositoryCount();
        // set the field null
        claim.setReportedDate(null);

        // Create the Claim, which fails.

        restClaimMockMvc
            .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(claim)))
            .andExpect(status().isBadRequest());

        assertSameRepositoryCount(databaseSizeBeforeTest);
    }

    @Test
    @Transactional
    void checkAmountClaimedIsRequired() throws Exception {
        long databaseSizeBeforeTest = getRepositoryCount();
        // set the field null
        claim.setAmountClaimed(null);

        // Create the Claim, which fails.

        restClaimMockMvc
            .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(claim)))
            .andExpect(status().isBadRequest());

        assertSameRepositoryCount(databaseSizeBeforeTest);
    }

    @Test
    @Transactional
    void getAllClaims() throws Exception {
        // Initialize the database
        insertedClaim = claimRepository.saveAndFlush(claim);

        // Get all the claimList
        restClaimMockMvc
            .perform(get(ENTITY_API_URL + "?sort=id,desc"))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON_VALUE))
            .andExpect(jsonPath("$.[*].id").value(hasItem(claim.getId().intValue())))
            .andExpect(jsonPath("$.[*].claimNumber").value(hasItem(DEFAULT_CLAIM_NUMBER)))
            .andExpect(jsonPath("$.[*].status").value(hasItem(DEFAULT_STATUS.toString())))
            .andExpect(jsonPath("$.[*].peril").value(hasItem(DEFAULT_PERIL.toString())))
            .andExpect(jsonPath("$.[*].lossDate").value(hasItem(DEFAULT_LOSS_DATE.toString())))
            .andExpect(jsonPath("$.[*].reportedDate").value(hasItem(DEFAULT_REPORTED_DATE.toString())))
            .andExpect(jsonPath("$.[*].description").value(hasItem(DEFAULT_DESCRIPTION)))
            .andExpect(jsonPath("$.[*].amountClaimed").value(hasItem(sameNumber(DEFAULT_AMOUNT_CLAIMED))))
            .andExpect(jsonPath("$.[*].amountApproved").value(hasItem(sameNumber(DEFAULT_AMOUNT_APPROVED))));
    }

    @SuppressWarnings({ "unchecked" })
    void getAllClaimsWithEagerRelationshipsIsEnabled() throws Exception {
        when(claimServiceMock.findAllWithEagerRelationships()).thenReturn(new ArrayList<>());

        restClaimMockMvc.perform(get(ENTITY_API_URL + "?eagerload=true")).andExpect(status().isOk());

        verify(claimServiceMock, times(1)).findAllWithEagerRelationships();
    }

    @SuppressWarnings({ "unchecked" })
    void getAllClaimsWithEagerRelationshipsIsNotEnabled() throws Exception {
        when(claimServiceMock.findAllWithEagerRelationships()).thenReturn(new ArrayList<>());

        restClaimMockMvc.perform(get(ENTITY_API_URL + "?eagerload=false")).andExpect(status().isOk());
        verify(claimRepositoryMock, times(1)).findAll(any(Pageable.class));
    }

    @Test
    @Transactional
    void getClaim() throws Exception {
        // Initialize the database
        insertedClaim = claimRepository.saveAndFlush(claim);

        // Get the claim
        restClaimMockMvc
            .perform(get(ENTITY_API_URL_ID, claim.getId()))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON_VALUE))
            .andExpect(jsonPath("$.id").value(claim.getId().intValue()))
            .andExpect(jsonPath("$.claimNumber").value(DEFAULT_CLAIM_NUMBER))
            .andExpect(jsonPath("$.status").value(DEFAULT_STATUS.toString()))
            .andExpect(jsonPath("$.peril").value(DEFAULT_PERIL.toString()))
            .andExpect(jsonPath("$.lossDate").value(DEFAULT_LOSS_DATE.toString()))
            .andExpect(jsonPath("$.reportedDate").value(DEFAULT_REPORTED_DATE.toString()))
            .andExpect(jsonPath("$.description").value(DEFAULT_DESCRIPTION))
            .andExpect(jsonPath("$.amountClaimed").value(sameNumber(DEFAULT_AMOUNT_CLAIMED)))
            .andExpect(jsonPath("$.amountApproved").value(sameNumber(DEFAULT_AMOUNT_APPROVED)));
    }

    @Test
    @Transactional
    void getNonExistingClaim() throws Exception {
        // Get the claim
        restClaimMockMvc.perform(get(ENTITY_API_URL_ID, Long.MAX_VALUE)).andExpect(status().isNotFound());
    }

    @Test
    @Transactional
    void putExistingClaim() throws Exception {
        // Initialize the database
        insertedClaim = claimRepository.saveAndFlush(claim);

        long databaseSizeBeforeUpdate = getRepositoryCount();

        // Update the claim
        Claim updatedClaim = claimRepository.findById(claim.getId()).orElseThrow();
        // Disconnect from session so that the updates on updatedClaim are not directly saved in db
        em.detach(updatedClaim);
        updatedClaim
            .claimNumber(UPDATED_CLAIM_NUMBER)
            .status(UPDATED_STATUS)
            .peril(UPDATED_PERIL)
            .lossDate(UPDATED_LOSS_DATE)
            .reportedDate(UPDATED_REPORTED_DATE)
            .description(UPDATED_DESCRIPTION)
            .amountClaimed(UPDATED_AMOUNT_CLAIMED)
            .amountApproved(UPDATED_AMOUNT_APPROVED);

        restClaimMockMvc
            .perform(
                put(ENTITY_API_URL_ID, updatedClaim.getId())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(om.writeValueAsBytes(updatedClaim))
            )
            .andExpect(status().isOk());

        // Validate the Claim in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
        assertPersistedClaimToMatchAllProperties(updatedClaim);
    }

    @Test
    @Transactional
    void putNonExistingClaim() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        claim.setId(longCount.incrementAndGet());

        // If the entity doesn't have an ID, it will throw BadRequestAlertException
        restClaimMockMvc
            .perform(put(ENTITY_API_URL_ID, claim.getId()).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(claim)))
            .andExpect(status().isBadRequest());

        // Validate the Claim in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void putWithIdMismatchClaim() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        claim.setId(longCount.incrementAndGet());

        // If url ID doesn't match entity ID, it will throw BadRequestAlertException
        restClaimMockMvc
            .perform(
                put(ENTITY_API_URL_ID, longCount.incrementAndGet())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(om.writeValueAsBytes(claim))
            )
            .andExpect(status().isBadRequest());

        // Validate the Claim in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void putWithMissingIdPathParamClaim() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        claim.setId(longCount.incrementAndGet());

        // If url ID doesn't match entity ID, it will throw BadRequestAlertException
        restClaimMockMvc
            .perform(put(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(claim)))
            .andExpect(status().isMethodNotAllowed());

        // Validate the Claim in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void partialUpdateClaimWithPatch() throws Exception {
        // Initialize the database
        insertedClaim = claimRepository.saveAndFlush(claim);

        long databaseSizeBeforeUpdate = getRepositoryCount();

        // Update the claim using partial update
        Claim partialUpdatedClaim = new Claim();
        partialUpdatedClaim.setId(claim.getId());

        partialUpdatedClaim
            .reportedDate(UPDATED_REPORTED_DATE)
            .description(UPDATED_DESCRIPTION)
            .amountClaimed(UPDATED_AMOUNT_CLAIMED)
            .amountApproved(UPDATED_AMOUNT_APPROVED);

        restClaimMockMvc
            .perform(
                patch(ENTITY_API_URL_ID, partialUpdatedClaim.getId())
                    .contentType("application/merge-patch+json")
                    .content(om.writeValueAsBytes(partialUpdatedClaim))
            )
            .andExpect(status().isOk());

        // Validate the Claim in the database

        assertSameRepositoryCount(databaseSizeBeforeUpdate);
        assertClaimUpdatableFieldsEquals(createUpdateProxyForBean(partialUpdatedClaim, claim), getPersistedClaim(claim));
    }

    @Test
    @Transactional
    void fullUpdateClaimWithPatch() throws Exception {
        // Initialize the database
        insertedClaim = claimRepository.saveAndFlush(claim);

        long databaseSizeBeforeUpdate = getRepositoryCount();

        // Update the claim using partial update
        Claim partialUpdatedClaim = new Claim();
        partialUpdatedClaim.setId(claim.getId());

        partialUpdatedClaim
            .claimNumber(UPDATED_CLAIM_NUMBER)
            .status(UPDATED_STATUS)
            .peril(UPDATED_PERIL)
            .lossDate(UPDATED_LOSS_DATE)
            .reportedDate(UPDATED_REPORTED_DATE)
            .description(UPDATED_DESCRIPTION)
            .amountClaimed(UPDATED_AMOUNT_CLAIMED)
            .amountApproved(UPDATED_AMOUNT_APPROVED);

        restClaimMockMvc
            .perform(
                patch(ENTITY_API_URL_ID, partialUpdatedClaim.getId())
                    .contentType("application/merge-patch+json")
                    .content(om.writeValueAsBytes(partialUpdatedClaim))
            )
            .andExpect(status().isOk());

        // Validate the Claim in the database

        assertSameRepositoryCount(databaseSizeBeforeUpdate);
        assertClaimUpdatableFieldsEquals(partialUpdatedClaim, getPersistedClaim(partialUpdatedClaim));
    }

    @Test
    @Transactional
    void patchNonExistingClaim() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        claim.setId(longCount.incrementAndGet());

        // If the entity doesn't have an ID, it will throw BadRequestAlertException
        restClaimMockMvc
            .perform(
                patch(ENTITY_API_URL_ID, claim.getId()).contentType("application/merge-patch+json").content(om.writeValueAsBytes(claim))
            )
            .andExpect(status().isBadRequest());

        // Validate the Claim in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void patchWithIdMismatchClaim() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        claim.setId(longCount.incrementAndGet());

        // If url ID doesn't match entity ID, it will throw BadRequestAlertException
        restClaimMockMvc
            .perform(
                patch(ENTITY_API_URL_ID, longCount.incrementAndGet())
                    .contentType("application/merge-patch+json")
                    .content(om.writeValueAsBytes(claim))
            )
            .andExpect(status().isBadRequest());

        // Validate the Claim in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void patchWithMissingIdPathParamClaim() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        claim.setId(longCount.incrementAndGet());

        // If url ID doesn't match entity ID, it will throw BadRequestAlertException
        restClaimMockMvc
            .perform(patch(ENTITY_API_URL).contentType("application/merge-patch+json").content(om.writeValueAsBytes(claim)))
            .andExpect(status().isMethodNotAllowed());

        // Validate the Claim in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void deleteClaim() throws Exception {
        // Initialize the database
        insertedClaim = claimRepository.saveAndFlush(claim);

        long databaseSizeBeforeDelete = getRepositoryCount();

        // Delete the claim
        restClaimMockMvc
            .perform(delete(ENTITY_API_URL_ID, claim.getId()).accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isNoContent());

        // Validate the database contains one less item
        assertDecrementedRepositoryCount(databaseSizeBeforeDelete);
    }

    protected long getRepositoryCount() {
        return claimRepository.count();
    }

    protected void assertIncrementedRepositoryCount(long countBefore) {
        assertThat(countBefore + 1).isEqualTo(getRepositoryCount());
    }

    protected void assertDecrementedRepositoryCount(long countBefore) {
        assertThat(countBefore - 1).isEqualTo(getRepositoryCount());
    }

    protected void assertSameRepositoryCount(long countBefore) {
        assertThat(countBefore).isEqualTo(getRepositoryCount());
    }

    protected Claim getPersistedClaim(Claim claim) {
        return claimRepository.findById(claim.getId()).orElseThrow();
    }

    protected void assertPersistedClaimToMatchAllProperties(Claim expectedClaim) {
        assertClaimAllPropertiesEquals(expectedClaim, getPersistedClaim(expectedClaim));
    }

    protected void assertPersistedClaimToMatchUpdatableProperties(Claim expectedClaim) {
        assertClaimAllUpdatablePropertiesEquals(expectedClaim, getPersistedClaim(expectedClaim));
    }
}
