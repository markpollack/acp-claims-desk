package com.example.claimsdesk.web.rest;

import static com.example.claimsdesk.domain.CoverageAsserts.*;
import static com.example.claimsdesk.web.rest.TestUtil.createUpdateProxyForBean;
import static com.example.claimsdesk.web.rest.TestUtil.sameNumber;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.claimsdesk.IntegrationTest;
import com.example.claimsdesk.domain.Coverage;
import com.example.claimsdesk.domain.Policy;
import com.example.claimsdesk.domain.enumeration.Peril;
import com.example.claimsdesk.repository.CoverageRepository;
import com.example.claimsdesk.security.AuthoritiesConstants;
import com.example.claimsdesk.service.CoverageService;
import jakarta.persistence.EntityManager;
import java.math.BigDecimal;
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
 * Integration tests for the {@link CoverageResource} REST controller.
 */
@IntegrationTest
@ExtendWith(MockitoExtension.class)
@AutoConfigureMockMvc
@WithMockUser(authorities = AuthoritiesConstants.SUPERVISOR)
class CoverageResourceIT {

    private static final Peril DEFAULT_PERIL = Peril.WATER;
    private static final Peril UPDATED_PERIL = Peril.FIRE;

    private static final BigDecimal DEFAULT_COVERAGE_LIMIT = new BigDecimal(0);
    private static final BigDecimal UPDATED_COVERAGE_LIMIT = new BigDecimal(1);

    private static final String ENTITY_API_URL = "/api/coverages";
    private static final String ENTITY_API_URL_ID = ENTITY_API_URL + "/{id}";

    private static final Random random = new Random();
    private static final AtomicLong longCount = new AtomicLong(random.nextInt() + 2L * Integer.MAX_VALUE);

    @Autowired
    private ObjectMapper om;

    @Autowired
    private CoverageRepository coverageRepository;

    @Mock
    private CoverageRepository coverageRepositoryMock;

    @Mock
    private CoverageService coverageServiceMock;

    @Autowired
    private EntityManager em;

    @Autowired
    private MockMvc restCoverageMockMvc;

    private Coverage coverage;

    private Coverage insertedCoverage;

    /**
     * Create an entity for this test.
     *
     * This is a static method, as tests for other entities might also need it,
     * if they test an entity which requires the current entity.
     */
    public static Coverage createEntity(EntityManager em) {
        Coverage coverage = new Coverage().peril(DEFAULT_PERIL).coverageLimit(DEFAULT_COVERAGE_LIMIT);
        // Add required entity
        Policy policy;
        if (TestUtil.findAll(em, Policy.class).isEmpty()) {
            policy = PolicyResourceIT.createEntity(em);
            em.persist(policy);
            em.flush();
        } else {
            policy = TestUtil.findAll(em, Policy.class).getFirst();
        }
        coverage.setPolicy(policy);
        return coverage;
    }

    /**
     * Create an updated entity for this test.
     *
     * This is a static method, as tests for other entities might also need it,
     * if they test an entity which requires the current entity.
     */
    public static Coverage createUpdatedEntity(EntityManager em) {
        Coverage updatedCoverage = new Coverage().peril(UPDATED_PERIL).coverageLimit(UPDATED_COVERAGE_LIMIT);
        // Add required entity
        Policy policy;
        if (TestUtil.findAll(em, Policy.class).isEmpty()) {
            policy = PolicyResourceIT.createUpdatedEntity(em);
            em.persist(policy);
            em.flush();
        } else {
            policy = TestUtil.findAll(em, Policy.class).getFirst();
        }
        updatedCoverage.setPolicy(policy);
        return updatedCoverage;
    }

    @BeforeEach
    void initTest() {
        coverage = createEntity(em);
    }

    @AfterEach
    void cleanup() {
        if (insertedCoverage != null) {
            coverageRepository.delete(insertedCoverage);
            insertedCoverage = null;
        }
    }

    @Test
    @Transactional
    void createCoverage() throws Exception {
        long databaseSizeBeforeCreate = getRepositoryCount();
        // Create the Coverage
        var returnedCoverage = om.readValue(
            restCoverageMockMvc
                .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(coverage)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString(),
            Coverage.class
        );

        // Validate the Coverage in the database
        assertIncrementedRepositoryCount(databaseSizeBeforeCreate);
        assertCoverageUpdatableFieldsEquals(returnedCoverage, getPersistedCoverage(returnedCoverage));

        insertedCoverage = returnedCoverage;
    }

    @Test
    @Transactional
    void createCoverageWithExistingId() throws Exception {
        // Create the Coverage with an existing ID
        coverage.setId(1L);

        long databaseSizeBeforeCreate = getRepositoryCount();

        // An entity with an existing ID cannot be created, so this API call must fail
        restCoverageMockMvc
            .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(coverage)))
            .andExpect(status().isBadRequest());

        // Validate the Coverage in the database
        assertSameRepositoryCount(databaseSizeBeforeCreate);
    }

    @Test
    @Transactional
    void checkPerilIsRequired() throws Exception {
        long databaseSizeBeforeTest = getRepositoryCount();
        // set the field null
        coverage.setPeril(null);

        // Create the Coverage, which fails.

        restCoverageMockMvc
            .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(coverage)))
            .andExpect(status().isBadRequest());

        assertSameRepositoryCount(databaseSizeBeforeTest);
    }

    @Test
    @Transactional
    void checkCoverageLimitIsRequired() throws Exception {
        long databaseSizeBeforeTest = getRepositoryCount();
        // set the field null
        coverage.setCoverageLimit(null);

        // Create the Coverage, which fails.

        restCoverageMockMvc
            .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(coverage)))
            .andExpect(status().isBadRequest());

        assertSameRepositoryCount(databaseSizeBeforeTest);
    }

    @Test
    @Transactional
    void getAllCoverages() throws Exception {
        // Initialize the database
        insertedCoverage = coverageRepository.saveAndFlush(coverage);

        // Get all the coverageList
        restCoverageMockMvc
            .perform(get(ENTITY_API_URL + "?sort=id,desc"))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON_VALUE))
            .andExpect(jsonPath("$.[*].id").value(hasItem(coverage.getId().intValue())))
            .andExpect(jsonPath("$.[*].peril").value(hasItem(DEFAULT_PERIL.toString())))
            .andExpect(jsonPath("$.[*].coverageLimit").value(hasItem(sameNumber(DEFAULT_COVERAGE_LIMIT))));
    }

    @SuppressWarnings({ "unchecked" })
    void getAllCoveragesWithEagerRelationshipsIsEnabled() throws Exception {
        when(coverageServiceMock.findAllWithEagerRelationships()).thenReturn(new ArrayList<>());

        restCoverageMockMvc.perform(get(ENTITY_API_URL + "?eagerload=true")).andExpect(status().isOk());

        verify(coverageServiceMock, times(1)).findAllWithEagerRelationships();
    }

    @SuppressWarnings({ "unchecked" })
    void getAllCoveragesWithEagerRelationshipsIsNotEnabled() throws Exception {
        when(coverageServiceMock.findAllWithEagerRelationships()).thenReturn(new ArrayList<>());

        restCoverageMockMvc.perform(get(ENTITY_API_URL + "?eagerload=false")).andExpect(status().isOk());
        verify(coverageRepositoryMock, times(1)).findAll(any(Pageable.class));
    }

    @Test
    @Transactional
    void getCoverage() throws Exception {
        // Initialize the database
        insertedCoverage = coverageRepository.saveAndFlush(coverage);

        // Get the coverage
        restCoverageMockMvc
            .perform(get(ENTITY_API_URL_ID, coverage.getId()))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON_VALUE))
            .andExpect(jsonPath("$.id").value(coverage.getId().intValue()))
            .andExpect(jsonPath("$.peril").value(DEFAULT_PERIL.toString()))
            .andExpect(jsonPath("$.coverageLimit").value(sameNumber(DEFAULT_COVERAGE_LIMIT)));
    }

    @Test
    @Transactional
    void getNonExistingCoverage() throws Exception {
        // Get the coverage
        restCoverageMockMvc.perform(get(ENTITY_API_URL_ID, Long.MAX_VALUE)).andExpect(status().isNotFound());
    }

    @Test
    @Transactional
    void putExistingCoverage() throws Exception {
        // Initialize the database
        insertedCoverage = coverageRepository.saveAndFlush(coverage);

        long databaseSizeBeforeUpdate = getRepositoryCount();

        // Update the coverage
        Coverage updatedCoverage = coverageRepository.findById(coverage.getId()).orElseThrow();
        // Disconnect from session so that the updates on updatedCoverage are not directly saved in db
        em.detach(updatedCoverage);
        updatedCoverage.peril(UPDATED_PERIL).coverageLimit(UPDATED_COVERAGE_LIMIT);

        restCoverageMockMvc
            .perform(
                put(ENTITY_API_URL_ID, updatedCoverage.getId())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(om.writeValueAsBytes(updatedCoverage))
            )
            .andExpect(status().isOk());

        // Validate the Coverage in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
        assertPersistedCoverageToMatchAllProperties(updatedCoverage);
    }

    @Test
    @Transactional
    void putNonExistingCoverage() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        coverage.setId(longCount.incrementAndGet());

        // If the entity doesn't have an ID, it will throw BadRequestAlertException
        restCoverageMockMvc
            .perform(
                put(ENTITY_API_URL_ID, coverage.getId()).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(coverage))
            )
            .andExpect(status().isBadRequest());

        // Validate the Coverage in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void putWithIdMismatchCoverage() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        coverage.setId(longCount.incrementAndGet());

        // If url ID doesn't match entity ID, it will throw BadRequestAlertException
        restCoverageMockMvc
            .perform(
                put(ENTITY_API_URL_ID, longCount.incrementAndGet())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(om.writeValueAsBytes(coverage))
            )
            .andExpect(status().isBadRequest());

        // Validate the Coverage in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void putWithMissingIdPathParamCoverage() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        coverage.setId(longCount.incrementAndGet());

        // If url ID doesn't match entity ID, it will throw BadRequestAlertException
        restCoverageMockMvc
            .perform(put(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(coverage)))
            .andExpect(status().isMethodNotAllowed());

        // Validate the Coverage in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void partialUpdateCoverageWithPatch() throws Exception {
        // Initialize the database
        insertedCoverage = coverageRepository.saveAndFlush(coverage);

        long databaseSizeBeforeUpdate = getRepositoryCount();

        // Update the coverage using partial update
        Coverage partialUpdatedCoverage = new Coverage();
        partialUpdatedCoverage.setId(coverage.getId());

        partialUpdatedCoverage.coverageLimit(UPDATED_COVERAGE_LIMIT);

        restCoverageMockMvc
            .perform(
                patch(ENTITY_API_URL_ID, partialUpdatedCoverage.getId())
                    .contentType("application/merge-patch+json")
                    .content(om.writeValueAsBytes(partialUpdatedCoverage))
            )
            .andExpect(status().isOk());

        // Validate the Coverage in the database

        assertSameRepositoryCount(databaseSizeBeforeUpdate);
        assertCoverageUpdatableFieldsEquals(createUpdateProxyForBean(partialUpdatedCoverage, coverage), getPersistedCoverage(coverage));
    }

    @Test
    @Transactional
    void fullUpdateCoverageWithPatch() throws Exception {
        // Initialize the database
        insertedCoverage = coverageRepository.saveAndFlush(coverage);

        long databaseSizeBeforeUpdate = getRepositoryCount();

        // Update the coverage using partial update
        Coverage partialUpdatedCoverage = new Coverage();
        partialUpdatedCoverage.setId(coverage.getId());

        partialUpdatedCoverage.peril(UPDATED_PERIL).coverageLimit(UPDATED_COVERAGE_LIMIT);

        restCoverageMockMvc
            .perform(
                patch(ENTITY_API_URL_ID, partialUpdatedCoverage.getId())
                    .contentType("application/merge-patch+json")
                    .content(om.writeValueAsBytes(partialUpdatedCoverage))
            )
            .andExpect(status().isOk());

        // Validate the Coverage in the database

        assertSameRepositoryCount(databaseSizeBeforeUpdate);
        assertCoverageUpdatableFieldsEquals(partialUpdatedCoverage, getPersistedCoverage(partialUpdatedCoverage));
    }

    @Test
    @Transactional
    void patchNonExistingCoverage() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        coverage.setId(longCount.incrementAndGet());

        // If the entity doesn't have an ID, it will throw BadRequestAlertException
        restCoverageMockMvc
            .perform(
                patch(ENTITY_API_URL_ID, coverage.getId())
                    .contentType("application/merge-patch+json")
                    .content(om.writeValueAsBytes(coverage))
            )
            .andExpect(status().isBadRequest());

        // Validate the Coverage in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void patchWithIdMismatchCoverage() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        coverage.setId(longCount.incrementAndGet());

        // If url ID doesn't match entity ID, it will throw BadRequestAlertException
        restCoverageMockMvc
            .perform(
                patch(ENTITY_API_URL_ID, longCount.incrementAndGet())
                    .contentType("application/merge-patch+json")
                    .content(om.writeValueAsBytes(coverage))
            )
            .andExpect(status().isBadRequest());

        // Validate the Coverage in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void patchWithMissingIdPathParamCoverage() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        coverage.setId(longCount.incrementAndGet());

        // If url ID doesn't match entity ID, it will throw BadRequestAlertException
        restCoverageMockMvc
            .perform(patch(ENTITY_API_URL).contentType("application/merge-patch+json").content(om.writeValueAsBytes(coverage)))
            .andExpect(status().isMethodNotAllowed());

        // Validate the Coverage in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void deleteCoverage() throws Exception {
        // Initialize the database
        insertedCoverage = coverageRepository.saveAndFlush(coverage);

        long databaseSizeBeforeDelete = getRepositoryCount();

        // Delete the coverage
        restCoverageMockMvc
            .perform(delete(ENTITY_API_URL_ID, coverage.getId()).accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isNoContent());

        // Validate the database contains one less item
        assertDecrementedRepositoryCount(databaseSizeBeforeDelete);
    }

    protected long getRepositoryCount() {
        return coverageRepository.count();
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

    protected Coverage getPersistedCoverage(Coverage coverage) {
        return coverageRepository.findById(coverage.getId()).orElseThrow();
    }

    protected void assertPersistedCoverageToMatchAllProperties(Coverage expectedCoverage) {
        assertCoverageAllPropertiesEquals(expectedCoverage, getPersistedCoverage(expectedCoverage));
    }

    protected void assertPersistedCoverageToMatchUpdatableProperties(Coverage expectedCoverage) {
        assertCoverageAllUpdatablePropertiesEquals(expectedCoverage, getPersistedCoverage(expectedCoverage));
    }
}
