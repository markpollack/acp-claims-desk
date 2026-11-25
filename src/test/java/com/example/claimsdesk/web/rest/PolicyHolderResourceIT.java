package com.example.claimsdesk.web.rest;

import static com.example.claimsdesk.core.domain.PolicyHolderAsserts.*;
import static com.example.claimsdesk.web.rest.TestUtil.createUpdateProxyForBean;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.claimsdesk.IntegrationTest;
import com.example.claimsdesk.core.AuthoritiesConstants;
import com.example.claimsdesk.core.data.PolicyHolderRepository;
import com.example.claimsdesk.core.domain.PolicyHolder;
import jakarta.persistence.EntityManager;
import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

/**
 * Integration tests for the {@link PolicyHolderResource} REST controller.
 */
@IntegrationTest
@AutoConfigureMockMvc
@WithMockUser(authorities = AuthoritiesConstants.SUPERVISOR)
class PolicyHolderResourceIT {

    private static final String DEFAULT_NAME = "AAAAAAAAAA";
    private static final String UPDATED_NAME = "BBBBBBBBBB";

    private static final String DEFAULT_EMAIL = "AAAAAAAAAA";
    private static final String UPDATED_EMAIL = "BBBBBBBBBB";

    private static final String DEFAULT_PHONE = "AAAAAAAAAA";
    private static final String UPDATED_PHONE = "BBBBBBBBBB";

    private static final String ENTITY_API_URL = "/api/policy-holders";
    private static final String ENTITY_API_URL_ID = ENTITY_API_URL + "/{id}";

    private static final Random random = new Random();
    private static final AtomicLong longCount = new AtomicLong(random.nextInt() + 2L * Integer.MAX_VALUE);

    @Autowired
    private ObjectMapper om;

    @Autowired
    private PolicyHolderRepository policyHolderRepository;

    @Autowired
    private EntityManager em;

    @Autowired
    private MockMvc restPolicyHolderMockMvc;

    private PolicyHolder policyHolder;

    private PolicyHolder insertedPolicyHolder;

    /**
     * Create an entity for this test.
     *
     * This is a static method, as tests for other entities might also need it,
     * if they test an entity which requires the current entity.
     */
    public static PolicyHolder createEntity() {
        return new PolicyHolder().name(DEFAULT_NAME).email(DEFAULT_EMAIL).phone(DEFAULT_PHONE);
    }

    /**
     * Create an updated entity for this test.
     *
     * This is a static method, as tests for other entities might also need it,
     * if they test an entity which requires the current entity.
     */
    public static PolicyHolder createUpdatedEntity() {
        return new PolicyHolder().name(UPDATED_NAME).email(UPDATED_EMAIL).phone(UPDATED_PHONE);
    }

    @BeforeEach
    void initTest() {
        policyHolder = createEntity();
    }

    @AfterEach
    void cleanup() {
        if (insertedPolicyHolder != null) {
            policyHolderRepository.delete(insertedPolicyHolder);
            insertedPolicyHolder = null;
        }
    }

    @Test
    @Transactional
    void createPolicyHolder() throws Exception {
        long databaseSizeBeforeCreate = getRepositoryCount();
        // Create the PolicyHolder
        var returnedPolicyHolder = om.readValue(
            restPolicyHolderMockMvc
                .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(policyHolder)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString(),
            PolicyHolder.class
        );

        // Validate the PolicyHolder in the database
        assertIncrementedRepositoryCount(databaseSizeBeforeCreate);
        assertPolicyHolderUpdatableFieldsEquals(returnedPolicyHolder, getPersistedPolicyHolder(returnedPolicyHolder));

        insertedPolicyHolder = returnedPolicyHolder;
    }

    @Test
    @Transactional
    void createPolicyHolderWithExistingId() throws Exception {
        // Create the PolicyHolder with an existing ID
        policyHolder.setId(1L);

        long databaseSizeBeforeCreate = getRepositoryCount();

        // An entity with an existing ID cannot be created, so this API call must fail
        restPolicyHolderMockMvc
            .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(policyHolder)))
            .andExpect(status().isBadRequest());

        // Validate the PolicyHolder in the database
        assertSameRepositoryCount(databaseSizeBeforeCreate);
    }

    @Test
    @Transactional
    void checkNameIsRequired() throws Exception {
        long databaseSizeBeforeTest = getRepositoryCount();
        // set the field null
        policyHolder.setName(null);

        // Create the PolicyHolder, which fails.

        restPolicyHolderMockMvc
            .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(policyHolder)))
            .andExpect(status().isBadRequest());

        assertSameRepositoryCount(databaseSizeBeforeTest);
    }

    @Test
    @Transactional
    void checkEmailIsRequired() throws Exception {
        long databaseSizeBeforeTest = getRepositoryCount();
        // set the field null
        policyHolder.setEmail(null);

        // Create the PolicyHolder, which fails.

        restPolicyHolderMockMvc
            .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(policyHolder)))
            .andExpect(status().isBadRequest());

        assertSameRepositoryCount(databaseSizeBeforeTest);
    }

    @Test
    @Transactional
    void getAllPolicyHolders() throws Exception {
        // Initialize the database
        insertedPolicyHolder = policyHolderRepository.saveAndFlush(policyHolder);

        // Get all the policyHolderList
        restPolicyHolderMockMvc
            .perform(get(ENTITY_API_URL + "?sort=id,desc"))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON_VALUE))
            .andExpect(jsonPath("$.[*].id").value(hasItem(policyHolder.getId().intValue())))
            .andExpect(jsonPath("$.[*].name").value(hasItem(DEFAULT_NAME)))
            .andExpect(jsonPath("$.[*].email").value(hasItem(DEFAULT_EMAIL)))
            .andExpect(jsonPath("$.[*].phone").value(hasItem(DEFAULT_PHONE)));
    }

    @Test
    @Transactional
    void getPolicyHolder() throws Exception {
        // Initialize the database
        insertedPolicyHolder = policyHolderRepository.saveAndFlush(policyHolder);

        // Get the policyHolder
        restPolicyHolderMockMvc
            .perform(get(ENTITY_API_URL_ID, policyHolder.getId()))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON_VALUE))
            .andExpect(jsonPath("$.id").value(policyHolder.getId().intValue()))
            .andExpect(jsonPath("$.name").value(DEFAULT_NAME))
            .andExpect(jsonPath("$.email").value(DEFAULT_EMAIL))
            .andExpect(jsonPath("$.phone").value(DEFAULT_PHONE));
    }

    @Test
    @Transactional
    void getNonExistingPolicyHolder() throws Exception {
        // Get the policyHolder
        restPolicyHolderMockMvc.perform(get(ENTITY_API_URL_ID, Long.MAX_VALUE)).andExpect(status().isNotFound());
    }

    @Test
    @Transactional
    void putExistingPolicyHolder() throws Exception {
        // Initialize the database
        insertedPolicyHolder = policyHolderRepository.saveAndFlush(policyHolder);

        long databaseSizeBeforeUpdate = getRepositoryCount();

        // Update the policyHolder
        PolicyHolder updatedPolicyHolder = policyHolderRepository.findById(policyHolder.getId()).orElseThrow();
        // Disconnect from session so that the updates on updatedPolicyHolder are not directly saved in db
        em.detach(updatedPolicyHolder);
        updatedPolicyHolder.name(UPDATED_NAME).email(UPDATED_EMAIL).phone(UPDATED_PHONE);

        restPolicyHolderMockMvc
            .perform(
                put(ENTITY_API_URL_ID, updatedPolicyHolder.getId())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(om.writeValueAsBytes(updatedPolicyHolder))
            )
            .andExpect(status().isOk());

        // Validate the PolicyHolder in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
        assertPersistedPolicyHolderToMatchAllProperties(updatedPolicyHolder);
    }

    @Test
    @Transactional
    void putNonExistingPolicyHolder() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        policyHolder.setId(longCount.incrementAndGet());

        // If the entity doesn't have an ID, it will throw BadRequestAlertException
        restPolicyHolderMockMvc
            .perform(
                put(ENTITY_API_URL_ID, policyHolder.getId())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(om.writeValueAsBytes(policyHolder))
            )
            .andExpect(status().isBadRequest());

        // Validate the PolicyHolder in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void putWithIdMismatchPolicyHolder() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        policyHolder.setId(longCount.incrementAndGet());

        // If url ID doesn't match entity ID, it will throw BadRequestAlertException
        restPolicyHolderMockMvc
            .perform(
                put(ENTITY_API_URL_ID, longCount.incrementAndGet())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(om.writeValueAsBytes(policyHolder))
            )
            .andExpect(status().isBadRequest());

        // Validate the PolicyHolder in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void putWithMissingIdPathParamPolicyHolder() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        policyHolder.setId(longCount.incrementAndGet());

        // If url ID doesn't match entity ID, it will throw BadRequestAlertException
        restPolicyHolderMockMvc
            .perform(put(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(policyHolder)))
            .andExpect(status().isMethodNotAllowed());

        // Validate the PolicyHolder in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void partialUpdatePolicyHolderWithPatch() throws Exception {
        // Initialize the database
        insertedPolicyHolder = policyHolderRepository.saveAndFlush(policyHolder);

        long databaseSizeBeforeUpdate = getRepositoryCount();

        // Update the policyHolder using partial update
        PolicyHolder partialUpdatedPolicyHolder = new PolicyHolder();
        partialUpdatedPolicyHolder.setId(policyHolder.getId());

        partialUpdatedPolicyHolder.email(UPDATED_EMAIL);

        restPolicyHolderMockMvc
            .perform(
                patch(ENTITY_API_URL_ID, partialUpdatedPolicyHolder.getId())
                    .contentType("application/merge-patch+json")
                    .content(om.writeValueAsBytes(partialUpdatedPolicyHolder))
            )
            .andExpect(status().isOk());

        // Validate the PolicyHolder in the database

        assertSameRepositoryCount(databaseSizeBeforeUpdate);
        assertPolicyHolderUpdatableFieldsEquals(
            createUpdateProxyForBean(partialUpdatedPolicyHolder, policyHolder),
            getPersistedPolicyHolder(policyHolder)
        );
    }

    @Test
    @Transactional
    void fullUpdatePolicyHolderWithPatch() throws Exception {
        // Initialize the database
        insertedPolicyHolder = policyHolderRepository.saveAndFlush(policyHolder);

        long databaseSizeBeforeUpdate = getRepositoryCount();

        // Update the policyHolder using partial update
        PolicyHolder partialUpdatedPolicyHolder = new PolicyHolder();
        partialUpdatedPolicyHolder.setId(policyHolder.getId());

        partialUpdatedPolicyHolder.name(UPDATED_NAME).email(UPDATED_EMAIL).phone(UPDATED_PHONE);

        restPolicyHolderMockMvc
            .perform(
                patch(ENTITY_API_URL_ID, partialUpdatedPolicyHolder.getId())
                    .contentType("application/merge-patch+json")
                    .content(om.writeValueAsBytes(partialUpdatedPolicyHolder))
            )
            .andExpect(status().isOk());

        // Validate the PolicyHolder in the database

        assertSameRepositoryCount(databaseSizeBeforeUpdate);
        assertPolicyHolderUpdatableFieldsEquals(partialUpdatedPolicyHolder, getPersistedPolicyHolder(partialUpdatedPolicyHolder));
    }

    @Test
    @Transactional
    void patchNonExistingPolicyHolder() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        policyHolder.setId(longCount.incrementAndGet());

        // If the entity doesn't have an ID, it will throw BadRequestAlertException
        restPolicyHolderMockMvc
            .perform(
                patch(ENTITY_API_URL_ID, policyHolder.getId())
                    .contentType("application/merge-patch+json")
                    .content(om.writeValueAsBytes(policyHolder))
            )
            .andExpect(status().isBadRequest());

        // Validate the PolicyHolder in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void patchWithIdMismatchPolicyHolder() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        policyHolder.setId(longCount.incrementAndGet());

        // If url ID doesn't match entity ID, it will throw BadRequestAlertException
        restPolicyHolderMockMvc
            .perform(
                patch(ENTITY_API_URL_ID, longCount.incrementAndGet())
                    .contentType("application/merge-patch+json")
                    .content(om.writeValueAsBytes(policyHolder))
            )
            .andExpect(status().isBadRequest());

        // Validate the PolicyHolder in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void patchWithMissingIdPathParamPolicyHolder() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        policyHolder.setId(longCount.incrementAndGet());

        // If url ID doesn't match entity ID, it will throw BadRequestAlertException
        restPolicyHolderMockMvc
            .perform(patch(ENTITY_API_URL).contentType("application/merge-patch+json").content(om.writeValueAsBytes(policyHolder)))
            .andExpect(status().isMethodNotAllowed());

        // Validate the PolicyHolder in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void deletePolicyHolder() throws Exception {
        // Initialize the database
        insertedPolicyHolder = policyHolderRepository.saveAndFlush(policyHolder);

        long databaseSizeBeforeDelete = getRepositoryCount();

        // Delete the policyHolder
        restPolicyHolderMockMvc
            .perform(delete(ENTITY_API_URL_ID, policyHolder.getId()).accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isNoContent());

        // Validate the database contains one less item
        assertDecrementedRepositoryCount(databaseSizeBeforeDelete);
    }

    protected long getRepositoryCount() {
        return policyHolderRepository.count();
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

    protected PolicyHolder getPersistedPolicyHolder(PolicyHolder policyHolder) {
        return policyHolderRepository.findById(policyHolder.getId()).orElseThrow();
    }

    protected void assertPersistedPolicyHolderToMatchAllProperties(PolicyHolder expectedPolicyHolder) {
        assertPolicyHolderAllPropertiesEquals(expectedPolicyHolder, getPersistedPolicyHolder(expectedPolicyHolder));
    }

    protected void assertPersistedPolicyHolderToMatchUpdatableProperties(PolicyHolder expectedPolicyHolder) {
        assertPolicyHolderAllUpdatablePropertiesEquals(expectedPolicyHolder, getPersistedPolicyHolder(expectedPolicyHolder));
    }
}
