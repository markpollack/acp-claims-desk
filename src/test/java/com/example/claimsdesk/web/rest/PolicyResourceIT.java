package com.example.claimsdesk.web.rest;

import static com.example.claimsdesk.domain.PolicyAsserts.*;
import static com.example.claimsdesk.web.rest.TestUtil.createUpdateProxyForBean;
import static com.example.claimsdesk.web.rest.TestUtil.sameNumber;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.claimsdesk.IntegrationTest;
import com.example.claimsdesk.domain.Policy;
import com.example.claimsdesk.domain.PolicyHolder;
import com.example.claimsdesk.domain.enumeration.PolicyStatus;
import com.example.claimsdesk.repository.PolicyRepository;
import com.example.claimsdesk.security.AuthoritiesConstants;
import com.example.claimsdesk.service.PolicyService;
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
 * Integration tests for the {@link PolicyResource} REST controller.
 */
@IntegrationTest
@ExtendWith(MockitoExtension.class)
@AutoConfigureMockMvc
@WithMockUser(authorities = AuthoritiesConstants.SUPERVISOR)
class PolicyResourceIT {

    private static final String DEFAULT_POLICY_NUMBER = "AAAAAAAAAA";
    private static final String UPDATED_POLICY_NUMBER = "BBBBBBBBBB";

    private static final PolicyStatus DEFAULT_STATUS = PolicyStatus.ACTIVE;
    private static final PolicyStatus UPDATED_STATUS = PolicyStatus.LAPSED;

    private static final LocalDate DEFAULT_START_DATE = LocalDate.ofEpochDay(0L);
    private static final LocalDate UPDATED_START_DATE = LocalDate.parse("2023-12-10");

    private static final LocalDate DEFAULT_END_DATE = LocalDate.ofEpochDay(0L);
    private static final LocalDate UPDATED_END_DATE = LocalDate.parse("2023-12-10");

    private static final BigDecimal DEFAULT_DEDUCTIBLE = new BigDecimal(0);
    private static final BigDecimal UPDATED_DEDUCTIBLE = new BigDecimal(1);

    private static final String DEFAULT_WORDING_FILE = "AAAAAAAAAA";
    private static final String UPDATED_WORDING_FILE = "BBBBBBBBBB";

    private static final String ENTITY_API_URL = "/api/policies";
    private static final String ENTITY_API_URL_ID = ENTITY_API_URL + "/{id}";

    private static final Random random = new Random();
    private static final AtomicLong longCount = new AtomicLong(random.nextInt() + 2L * Integer.MAX_VALUE);

    @Autowired
    private ObjectMapper om;

    @Autowired
    private PolicyRepository policyRepository;

    @Mock
    private PolicyRepository policyRepositoryMock;

    @Mock
    private PolicyService policyServiceMock;

    @Autowired
    private EntityManager em;

    @Autowired
    private MockMvc restPolicyMockMvc;

    private Policy policy;

    private Policy insertedPolicy;

    /**
     * Create an entity for this test.
     *
     * This is a static method, as tests for other entities might also need it,
     * if they test an entity which requires the current entity.
     */
    public static Policy createEntity(EntityManager em) {
        Policy policy = new Policy()
            .policyNumber(DEFAULT_POLICY_NUMBER)
            .status(DEFAULT_STATUS)
            .startDate(DEFAULT_START_DATE)
            .endDate(DEFAULT_END_DATE)
            .deductible(DEFAULT_DEDUCTIBLE)
            .wordingFile(DEFAULT_WORDING_FILE);
        // Add required entity
        PolicyHolder policyHolder;
        if (TestUtil.findAll(em, PolicyHolder.class).isEmpty()) {
            policyHolder = PolicyHolderResourceIT.createEntity();
            em.persist(policyHolder);
            em.flush();
        } else {
            policyHolder = TestUtil.findAll(em, PolicyHolder.class).getFirst();
        }
        policy.setPolicyHolder(policyHolder);
        return policy;
    }

    /**
     * Create an updated entity for this test.
     *
     * This is a static method, as tests for other entities might also need it,
     * if they test an entity which requires the current entity.
     */
    public static Policy createUpdatedEntity(EntityManager em) {
        Policy updatedPolicy = new Policy()
            .policyNumber(UPDATED_POLICY_NUMBER)
            .status(UPDATED_STATUS)
            .startDate(UPDATED_START_DATE)
            .endDate(UPDATED_END_DATE)
            .deductible(UPDATED_DEDUCTIBLE)
            .wordingFile(UPDATED_WORDING_FILE);
        // Add required entity
        PolicyHolder policyHolder;
        if (TestUtil.findAll(em, PolicyHolder.class).isEmpty()) {
            policyHolder = PolicyHolderResourceIT.createUpdatedEntity();
            em.persist(policyHolder);
            em.flush();
        } else {
            policyHolder = TestUtil.findAll(em, PolicyHolder.class).getFirst();
        }
        updatedPolicy.setPolicyHolder(policyHolder);
        return updatedPolicy;
    }

    @BeforeEach
    void initTest() {
        policy = createEntity(em);
    }

    @AfterEach
    void cleanup() {
        if (insertedPolicy != null) {
            policyRepository.delete(insertedPolicy);
            insertedPolicy = null;
        }
    }

    @Test
    @Transactional
    void createPolicy() throws Exception {
        long databaseSizeBeforeCreate = getRepositoryCount();
        // Create the Policy
        var returnedPolicy = om.readValue(
            restPolicyMockMvc
                .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(policy)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString(),
            Policy.class
        );

        // Validate the Policy in the database
        assertIncrementedRepositoryCount(databaseSizeBeforeCreate);
        assertPolicyUpdatableFieldsEquals(returnedPolicy, getPersistedPolicy(returnedPolicy));

        insertedPolicy = returnedPolicy;
    }

    @Test
    @Transactional
    void createPolicyWithExistingId() throws Exception {
        // Create the Policy with an existing ID
        policy.setId(1L);

        long databaseSizeBeforeCreate = getRepositoryCount();

        // An entity with an existing ID cannot be created, so this API call must fail
        restPolicyMockMvc
            .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(policy)))
            .andExpect(status().isBadRequest());

        // Validate the Policy in the database
        assertSameRepositoryCount(databaseSizeBeforeCreate);
    }

    @Test
    @Transactional
    void checkPolicyNumberIsRequired() throws Exception {
        long databaseSizeBeforeTest = getRepositoryCount();
        // set the field null
        policy.setPolicyNumber(null);

        // Create the Policy, which fails.

        restPolicyMockMvc
            .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(policy)))
            .andExpect(status().isBadRequest());

        assertSameRepositoryCount(databaseSizeBeforeTest);
    }

    @Test
    @Transactional
    void checkStatusIsRequired() throws Exception {
        long databaseSizeBeforeTest = getRepositoryCount();
        // set the field null
        policy.setStatus(null);

        // Create the Policy, which fails.

        restPolicyMockMvc
            .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(policy)))
            .andExpect(status().isBadRequest());

        assertSameRepositoryCount(databaseSizeBeforeTest);
    }

    @Test
    @Transactional
    void checkStartDateIsRequired() throws Exception {
        long databaseSizeBeforeTest = getRepositoryCount();
        // set the field null
        policy.setStartDate(null);

        // Create the Policy, which fails.

        restPolicyMockMvc
            .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(policy)))
            .andExpect(status().isBadRequest());

        assertSameRepositoryCount(databaseSizeBeforeTest);
    }

    @Test
    @Transactional
    void checkEndDateIsRequired() throws Exception {
        long databaseSizeBeforeTest = getRepositoryCount();
        // set the field null
        policy.setEndDate(null);

        // Create the Policy, which fails.

        restPolicyMockMvc
            .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(policy)))
            .andExpect(status().isBadRequest());

        assertSameRepositoryCount(databaseSizeBeforeTest);
    }

    @Test
    @Transactional
    void checkDeductibleIsRequired() throws Exception {
        long databaseSizeBeforeTest = getRepositoryCount();
        // set the field null
        policy.setDeductible(null);

        // Create the Policy, which fails.

        restPolicyMockMvc
            .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(policy)))
            .andExpect(status().isBadRequest());

        assertSameRepositoryCount(databaseSizeBeforeTest);
    }

    @Test
    @Transactional
    void checkWordingFileIsRequired() throws Exception {
        long databaseSizeBeforeTest = getRepositoryCount();
        // set the field null
        policy.setWordingFile(null);

        // Create the Policy, which fails.

        restPolicyMockMvc
            .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(policy)))
            .andExpect(status().isBadRequest());

        assertSameRepositoryCount(databaseSizeBeforeTest);
    }

    @Test
    @Transactional
    void getAllPolicies() throws Exception {
        // Initialize the database
        insertedPolicy = policyRepository.saveAndFlush(policy);

        // Get all the policyList
        restPolicyMockMvc
            .perform(get(ENTITY_API_URL + "?sort=id,desc"))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON_VALUE))
            .andExpect(jsonPath("$.[*].id").value(hasItem(policy.getId().intValue())))
            .andExpect(jsonPath("$.[*].policyNumber").value(hasItem(DEFAULT_POLICY_NUMBER)))
            .andExpect(jsonPath("$.[*].status").value(hasItem(DEFAULT_STATUS.toString())))
            .andExpect(jsonPath("$.[*].startDate").value(hasItem(DEFAULT_START_DATE.toString())))
            .andExpect(jsonPath("$.[*].endDate").value(hasItem(DEFAULT_END_DATE.toString())))
            .andExpect(jsonPath("$.[*].deductible").value(hasItem(sameNumber(DEFAULT_DEDUCTIBLE))))
            .andExpect(jsonPath("$.[*].wordingFile").value(hasItem(DEFAULT_WORDING_FILE)));
    }

    @SuppressWarnings({ "unchecked" })
    void getAllPoliciesWithEagerRelationshipsIsEnabled() throws Exception {
        when(policyServiceMock.findAllWithEagerRelationships()).thenReturn(new ArrayList<>());

        restPolicyMockMvc.perform(get(ENTITY_API_URL + "?eagerload=true")).andExpect(status().isOk());

        verify(policyServiceMock, times(1)).findAllWithEagerRelationships();
    }

    @SuppressWarnings({ "unchecked" })
    void getAllPoliciesWithEagerRelationshipsIsNotEnabled() throws Exception {
        when(policyServiceMock.findAllWithEagerRelationships()).thenReturn(new ArrayList<>());

        restPolicyMockMvc.perform(get(ENTITY_API_URL + "?eagerload=false")).andExpect(status().isOk());
        verify(policyRepositoryMock, times(1)).findAll(any(Pageable.class));
    }

    @Test
    @Transactional
    void getPolicy() throws Exception {
        // Initialize the database
        insertedPolicy = policyRepository.saveAndFlush(policy);

        // Get the policy
        restPolicyMockMvc
            .perform(get(ENTITY_API_URL_ID, policy.getId()))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON_VALUE))
            .andExpect(jsonPath("$.id").value(policy.getId().intValue()))
            .andExpect(jsonPath("$.policyNumber").value(DEFAULT_POLICY_NUMBER))
            .andExpect(jsonPath("$.status").value(DEFAULT_STATUS.toString()))
            .andExpect(jsonPath("$.startDate").value(DEFAULT_START_DATE.toString()))
            .andExpect(jsonPath("$.endDate").value(DEFAULT_END_DATE.toString()))
            .andExpect(jsonPath("$.deductible").value(sameNumber(DEFAULT_DEDUCTIBLE)))
            .andExpect(jsonPath("$.wordingFile").value(DEFAULT_WORDING_FILE));
    }

    @Test
    @Transactional
    void getNonExistingPolicy() throws Exception {
        // Get the policy
        restPolicyMockMvc.perform(get(ENTITY_API_URL_ID, Long.MAX_VALUE)).andExpect(status().isNotFound());
    }

    @Test
    @Transactional
    void putExistingPolicy() throws Exception {
        // Initialize the database
        insertedPolicy = policyRepository.saveAndFlush(policy);

        long databaseSizeBeforeUpdate = getRepositoryCount();

        // Update the policy
        Policy updatedPolicy = policyRepository.findById(policy.getId()).orElseThrow();
        // Disconnect from session so that the updates on updatedPolicy are not directly saved in db
        em.detach(updatedPolicy);
        updatedPolicy
            .policyNumber(UPDATED_POLICY_NUMBER)
            .status(UPDATED_STATUS)
            .startDate(UPDATED_START_DATE)
            .endDate(UPDATED_END_DATE)
            .deductible(UPDATED_DEDUCTIBLE)
            .wordingFile(UPDATED_WORDING_FILE);

        restPolicyMockMvc
            .perform(
                put(ENTITY_API_URL_ID, updatedPolicy.getId())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(om.writeValueAsBytes(updatedPolicy))
            )
            .andExpect(status().isOk());

        // Validate the Policy in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
        assertPersistedPolicyToMatchAllProperties(updatedPolicy);
    }

    @Test
    @Transactional
    void putNonExistingPolicy() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        policy.setId(longCount.incrementAndGet());

        // If the entity doesn't have an ID, it will throw BadRequestAlertException
        restPolicyMockMvc
            .perform(put(ENTITY_API_URL_ID, policy.getId()).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(policy)))
            .andExpect(status().isBadRequest());

        // Validate the Policy in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void putWithIdMismatchPolicy() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        policy.setId(longCount.incrementAndGet());

        // If url ID doesn't match entity ID, it will throw BadRequestAlertException
        restPolicyMockMvc
            .perform(
                put(ENTITY_API_URL_ID, longCount.incrementAndGet())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(om.writeValueAsBytes(policy))
            )
            .andExpect(status().isBadRequest());

        // Validate the Policy in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void putWithMissingIdPathParamPolicy() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        policy.setId(longCount.incrementAndGet());

        // If url ID doesn't match entity ID, it will throw BadRequestAlertException
        restPolicyMockMvc
            .perform(put(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(policy)))
            .andExpect(status().isMethodNotAllowed());

        // Validate the Policy in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void partialUpdatePolicyWithPatch() throws Exception {
        // Initialize the database
        insertedPolicy = policyRepository.saveAndFlush(policy);

        long databaseSizeBeforeUpdate = getRepositoryCount();

        // Update the policy using partial update
        Policy partialUpdatedPolicy = new Policy();
        partialUpdatedPolicy.setId(policy.getId());

        partialUpdatedPolicy.status(UPDATED_STATUS);

        restPolicyMockMvc
            .perform(
                patch(ENTITY_API_URL_ID, partialUpdatedPolicy.getId())
                    .contentType("application/merge-patch+json")
                    .content(om.writeValueAsBytes(partialUpdatedPolicy))
            )
            .andExpect(status().isOk());

        // Validate the Policy in the database

        assertSameRepositoryCount(databaseSizeBeforeUpdate);
        assertPolicyUpdatableFieldsEquals(createUpdateProxyForBean(partialUpdatedPolicy, policy), getPersistedPolicy(policy));
    }

    @Test
    @Transactional
    void fullUpdatePolicyWithPatch() throws Exception {
        // Initialize the database
        insertedPolicy = policyRepository.saveAndFlush(policy);

        long databaseSizeBeforeUpdate = getRepositoryCount();

        // Update the policy using partial update
        Policy partialUpdatedPolicy = new Policy();
        partialUpdatedPolicy.setId(policy.getId());

        partialUpdatedPolicy
            .policyNumber(UPDATED_POLICY_NUMBER)
            .status(UPDATED_STATUS)
            .startDate(UPDATED_START_DATE)
            .endDate(UPDATED_END_DATE)
            .deductible(UPDATED_DEDUCTIBLE)
            .wordingFile(UPDATED_WORDING_FILE);

        restPolicyMockMvc
            .perform(
                patch(ENTITY_API_URL_ID, partialUpdatedPolicy.getId())
                    .contentType("application/merge-patch+json")
                    .content(om.writeValueAsBytes(partialUpdatedPolicy))
            )
            .andExpect(status().isOk());

        // Validate the Policy in the database

        assertSameRepositoryCount(databaseSizeBeforeUpdate);
        assertPolicyUpdatableFieldsEquals(partialUpdatedPolicy, getPersistedPolicy(partialUpdatedPolicy));
    }

    @Test
    @Transactional
    void patchNonExistingPolicy() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        policy.setId(longCount.incrementAndGet());

        // If the entity doesn't have an ID, it will throw BadRequestAlertException
        restPolicyMockMvc
            .perform(
                patch(ENTITY_API_URL_ID, policy.getId()).contentType("application/merge-patch+json").content(om.writeValueAsBytes(policy))
            )
            .andExpect(status().isBadRequest());

        // Validate the Policy in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void patchWithIdMismatchPolicy() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        policy.setId(longCount.incrementAndGet());

        // If url ID doesn't match entity ID, it will throw BadRequestAlertException
        restPolicyMockMvc
            .perform(
                patch(ENTITY_API_URL_ID, longCount.incrementAndGet())
                    .contentType("application/merge-patch+json")
                    .content(om.writeValueAsBytes(policy))
            )
            .andExpect(status().isBadRequest());

        // Validate the Policy in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void patchWithMissingIdPathParamPolicy() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        policy.setId(longCount.incrementAndGet());

        // If url ID doesn't match entity ID, it will throw BadRequestAlertException
        restPolicyMockMvc
            .perform(patch(ENTITY_API_URL).contentType("application/merge-patch+json").content(om.writeValueAsBytes(policy)))
            .andExpect(status().isMethodNotAllowed());

        // Validate the Policy in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void deletePolicy() throws Exception {
        // Initialize the database
        insertedPolicy = policyRepository.saveAndFlush(policy);

        long databaseSizeBeforeDelete = getRepositoryCount();

        // Delete the policy
        restPolicyMockMvc
            .perform(delete(ENTITY_API_URL_ID, policy.getId()).accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isNoContent());

        // Validate the database contains one less item
        assertDecrementedRepositoryCount(databaseSizeBeforeDelete);
    }

    protected long getRepositoryCount() {
        return policyRepository.count();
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

    protected Policy getPersistedPolicy(Policy policy) {
        return policyRepository.findById(policy.getId()).orElseThrow();
    }

    protected void assertPersistedPolicyToMatchAllProperties(Policy expectedPolicy) {
        assertPolicyAllPropertiesEquals(expectedPolicy, getPersistedPolicy(expectedPolicy));
    }

    protected void assertPersistedPolicyToMatchUpdatableProperties(Policy expectedPolicy) {
        assertPolicyAllUpdatablePropertiesEquals(expectedPolicy, getPersistedPolicy(expectedPolicy));
    }
}
