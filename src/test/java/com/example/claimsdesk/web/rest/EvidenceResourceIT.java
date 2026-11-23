package com.example.claimsdesk.web.rest;

import static com.example.claimsdesk.domain.EvidenceAsserts.*;
import static com.example.claimsdesk.web.rest.TestUtil.createUpdateProxyForBean;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.claimsdesk.IntegrationTest;
import com.example.claimsdesk.domain.Claim;
import com.example.claimsdesk.domain.Evidence;
import com.example.claimsdesk.domain.enumeration.EvidenceKind;
import com.example.claimsdesk.repository.EvidenceRepository;
import com.example.claimsdesk.security.AuthoritiesConstants;
import com.example.claimsdesk.service.EvidenceService;
import jakarta.persistence.EntityManager;
import java.time.Instant;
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
 * Integration tests for the {@link EvidenceResource} REST controller.
 */
@IntegrationTest
@ExtendWith(MockitoExtension.class)
@AutoConfigureMockMvc
@WithMockUser(authorities = AuthoritiesConstants.SUPERVISOR)
class EvidenceResourceIT {

    private static final EvidenceKind DEFAULT_KIND = EvidenceKind.INTAKE_NOTE;
    private static final EvidenceKind UPDATED_KIND = EvidenceKind.STATEMENT;

    private static final String DEFAULT_FILE_NAME = "AAAAAAAAAA";
    private static final String UPDATED_FILE_NAME = "BBBBBBBBBB";

    private static final String DEFAULT_DESCRIPTION = "AAAAAAAAAA";
    private static final String UPDATED_DESCRIPTION = "BBBBBBBBBB";

    private static final Instant DEFAULT_UPLOADED_AT = Instant.ofEpochMilli(0L);
    private static final Instant UPDATED_UPLOADED_AT = Instant.ofEpochMilli(1702222939706L);

    private static final String ENTITY_API_URL = "/api/evidences";
    private static final String ENTITY_API_URL_ID = ENTITY_API_URL + "/{id}";

    private static final Random random = new Random();
    private static final AtomicLong longCount = new AtomicLong(random.nextInt() + 2L * Integer.MAX_VALUE);

    @Autowired
    private ObjectMapper om;

    @Autowired
    private EvidenceRepository evidenceRepository;

    @Mock
    private EvidenceRepository evidenceRepositoryMock;

    @Mock
    private EvidenceService evidenceServiceMock;

    @Autowired
    private EntityManager em;

    @Autowired
    private MockMvc restEvidenceMockMvc;

    private Evidence evidence;

    private Evidence insertedEvidence;

    /**
     * Create an entity for this test.
     *
     * This is a static method, as tests for other entities might also need it,
     * if they test an entity which requires the current entity.
     */
    public static Evidence createEntity(EntityManager em) {
        Evidence evidence = new Evidence()
            .kind(DEFAULT_KIND)
            .fileName(DEFAULT_FILE_NAME)
            .description(DEFAULT_DESCRIPTION)
            .uploadedAt(DEFAULT_UPLOADED_AT);
        // Add required entity
        Claim claim;
        if (TestUtil.findAll(em, Claim.class).isEmpty()) {
            claim = ClaimResourceIT.createEntity(em);
            em.persist(claim);
            em.flush();
        } else {
            claim = TestUtil.findAll(em, Claim.class).getFirst();
        }
        evidence.setClaim(claim);
        return evidence;
    }

    /**
     * Create an updated entity for this test.
     *
     * This is a static method, as tests for other entities might also need it,
     * if they test an entity which requires the current entity.
     */
    public static Evidence createUpdatedEntity(EntityManager em) {
        Evidence updatedEvidence = new Evidence()
            .kind(UPDATED_KIND)
            .fileName(UPDATED_FILE_NAME)
            .description(UPDATED_DESCRIPTION)
            .uploadedAt(UPDATED_UPLOADED_AT);
        // Add required entity
        Claim claim;
        if (TestUtil.findAll(em, Claim.class).isEmpty()) {
            claim = ClaimResourceIT.createUpdatedEntity(em);
            em.persist(claim);
            em.flush();
        } else {
            claim = TestUtil.findAll(em, Claim.class).getFirst();
        }
        updatedEvidence.setClaim(claim);
        return updatedEvidence;
    }

    @BeforeEach
    void initTest() {
        evidence = createEntity(em);
    }

    @AfterEach
    void cleanup() {
        if (insertedEvidence != null) {
            evidenceRepository.delete(insertedEvidence);
            insertedEvidence = null;
        }
    }

    @Test
    @Transactional
    void createEvidence() throws Exception {
        long databaseSizeBeforeCreate = getRepositoryCount();
        // Create the Evidence
        var returnedEvidence = om.readValue(
            restEvidenceMockMvc
                .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(evidence)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString(),
            Evidence.class
        );

        // Validate the Evidence in the database
        assertIncrementedRepositoryCount(databaseSizeBeforeCreate);
        assertEvidenceUpdatableFieldsEquals(returnedEvidence, getPersistedEvidence(returnedEvidence));

        insertedEvidence = returnedEvidence;
    }

    @Test
    @Transactional
    void createEvidenceWithExistingId() throws Exception {
        // Create the Evidence with an existing ID
        evidence.setId(1L);

        long databaseSizeBeforeCreate = getRepositoryCount();

        // An entity with an existing ID cannot be created, so this API call must fail
        restEvidenceMockMvc
            .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(evidence)))
            .andExpect(status().isBadRequest());

        // Validate the Evidence in the database
        assertSameRepositoryCount(databaseSizeBeforeCreate);
    }

    @Test
    @Transactional
    void checkKindIsRequired() throws Exception {
        long databaseSizeBeforeTest = getRepositoryCount();
        // set the field null
        evidence.setKind(null);

        // Create the Evidence, which fails.

        restEvidenceMockMvc
            .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(evidence)))
            .andExpect(status().isBadRequest());

        assertSameRepositoryCount(databaseSizeBeforeTest);
    }

    @Test
    @Transactional
    void checkFileNameIsRequired() throws Exception {
        long databaseSizeBeforeTest = getRepositoryCount();
        // set the field null
        evidence.setFileName(null);

        // Create the Evidence, which fails.

        restEvidenceMockMvc
            .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(evidence)))
            .andExpect(status().isBadRequest());

        assertSameRepositoryCount(databaseSizeBeforeTest);
    }

    @Test
    @Transactional
    void checkUploadedAtIsRequired() throws Exception {
        long databaseSizeBeforeTest = getRepositoryCount();
        // set the field null
        evidence.setUploadedAt(null);

        // Create the Evidence, which fails.

        restEvidenceMockMvc
            .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(evidence)))
            .andExpect(status().isBadRequest());

        assertSameRepositoryCount(databaseSizeBeforeTest);
    }

    @Test
    @Transactional
    void getAllEvidences() throws Exception {
        // Initialize the database
        insertedEvidence = evidenceRepository.saveAndFlush(evidence);

        // Get all the evidenceList
        restEvidenceMockMvc
            .perform(get(ENTITY_API_URL + "?sort=id,desc"))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON_VALUE))
            .andExpect(jsonPath("$.[*].id").value(hasItem(evidence.getId().intValue())))
            .andExpect(jsonPath("$.[*].kind").value(hasItem(DEFAULT_KIND.toString())))
            .andExpect(jsonPath("$.[*].fileName").value(hasItem(DEFAULT_FILE_NAME)))
            .andExpect(jsonPath("$.[*].description").value(hasItem(DEFAULT_DESCRIPTION)))
            .andExpect(jsonPath("$.[*].uploadedAt").value(hasItem(DEFAULT_UPLOADED_AT.toString())));
    }

    @SuppressWarnings({ "unchecked" })
    void getAllEvidencesWithEagerRelationshipsIsEnabled() throws Exception {
        when(evidenceServiceMock.findAllWithEagerRelationships()).thenReturn(new ArrayList<>());

        restEvidenceMockMvc.perform(get(ENTITY_API_URL + "?eagerload=true")).andExpect(status().isOk());

        verify(evidenceServiceMock, times(1)).findAllWithEagerRelationships();
    }

    @SuppressWarnings({ "unchecked" })
    void getAllEvidencesWithEagerRelationshipsIsNotEnabled() throws Exception {
        when(evidenceServiceMock.findAllWithEagerRelationships()).thenReturn(new ArrayList<>());

        restEvidenceMockMvc.perform(get(ENTITY_API_URL + "?eagerload=false")).andExpect(status().isOk());
        verify(evidenceRepositoryMock, times(1)).findAll(any(Pageable.class));
    }

    @Test
    @Transactional
    void getEvidence() throws Exception {
        // Initialize the database
        insertedEvidence = evidenceRepository.saveAndFlush(evidence);

        // Get the evidence
        restEvidenceMockMvc
            .perform(get(ENTITY_API_URL_ID, evidence.getId()))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON_VALUE))
            .andExpect(jsonPath("$.id").value(evidence.getId().intValue()))
            .andExpect(jsonPath("$.kind").value(DEFAULT_KIND.toString()))
            .andExpect(jsonPath("$.fileName").value(DEFAULT_FILE_NAME))
            .andExpect(jsonPath("$.description").value(DEFAULT_DESCRIPTION))
            .andExpect(jsonPath("$.uploadedAt").value(DEFAULT_UPLOADED_AT.toString()));
    }

    @Test
    @Transactional
    void getNonExistingEvidence() throws Exception {
        // Get the evidence
        restEvidenceMockMvc.perform(get(ENTITY_API_URL_ID, Long.MAX_VALUE)).andExpect(status().isNotFound());
    }

    @Test
    @Transactional
    void putExistingEvidence() throws Exception {
        // Initialize the database
        insertedEvidence = evidenceRepository.saveAndFlush(evidence);

        long databaseSizeBeforeUpdate = getRepositoryCount();

        // Update the evidence
        Evidence updatedEvidence = evidenceRepository.findById(evidence.getId()).orElseThrow();
        // Disconnect from session so that the updates on updatedEvidence are not directly saved in db
        em.detach(updatedEvidence);
        updatedEvidence.kind(UPDATED_KIND).fileName(UPDATED_FILE_NAME).description(UPDATED_DESCRIPTION).uploadedAt(UPDATED_UPLOADED_AT);

        restEvidenceMockMvc
            .perform(
                put(ENTITY_API_URL_ID, updatedEvidence.getId())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(om.writeValueAsBytes(updatedEvidence))
            )
            .andExpect(status().isOk());

        // Validate the Evidence in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
        assertPersistedEvidenceToMatchAllProperties(updatedEvidence);
    }

    @Test
    @Transactional
    void putNonExistingEvidence() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        evidence.setId(longCount.incrementAndGet());

        // If the entity doesn't have an ID, it will throw BadRequestAlertException
        restEvidenceMockMvc
            .perform(
                put(ENTITY_API_URL_ID, evidence.getId()).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(evidence))
            )
            .andExpect(status().isBadRequest());

        // Validate the Evidence in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void putWithIdMismatchEvidence() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        evidence.setId(longCount.incrementAndGet());

        // If url ID doesn't match entity ID, it will throw BadRequestAlertException
        restEvidenceMockMvc
            .perform(
                put(ENTITY_API_URL_ID, longCount.incrementAndGet())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(om.writeValueAsBytes(evidence))
            )
            .andExpect(status().isBadRequest());

        // Validate the Evidence in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void putWithMissingIdPathParamEvidence() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        evidence.setId(longCount.incrementAndGet());

        // If url ID doesn't match entity ID, it will throw BadRequestAlertException
        restEvidenceMockMvc
            .perform(put(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(evidence)))
            .andExpect(status().isMethodNotAllowed());

        // Validate the Evidence in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void partialUpdateEvidenceWithPatch() throws Exception {
        // Initialize the database
        insertedEvidence = evidenceRepository.saveAndFlush(evidence);

        long databaseSizeBeforeUpdate = getRepositoryCount();

        // Update the evidence using partial update
        Evidence partialUpdatedEvidence = new Evidence();
        partialUpdatedEvidence.setId(evidence.getId());

        partialUpdatedEvidence.fileName(UPDATED_FILE_NAME);

        restEvidenceMockMvc
            .perform(
                patch(ENTITY_API_URL_ID, partialUpdatedEvidence.getId())
                    .contentType("application/merge-patch+json")
                    .content(om.writeValueAsBytes(partialUpdatedEvidence))
            )
            .andExpect(status().isOk());

        // Validate the Evidence in the database

        assertSameRepositoryCount(databaseSizeBeforeUpdate);
        assertEvidenceUpdatableFieldsEquals(createUpdateProxyForBean(partialUpdatedEvidence, evidence), getPersistedEvidence(evidence));
    }

    @Test
    @Transactional
    void fullUpdateEvidenceWithPatch() throws Exception {
        // Initialize the database
        insertedEvidence = evidenceRepository.saveAndFlush(evidence);

        long databaseSizeBeforeUpdate = getRepositoryCount();

        // Update the evidence using partial update
        Evidence partialUpdatedEvidence = new Evidence();
        partialUpdatedEvidence.setId(evidence.getId());

        partialUpdatedEvidence
            .kind(UPDATED_KIND)
            .fileName(UPDATED_FILE_NAME)
            .description(UPDATED_DESCRIPTION)
            .uploadedAt(UPDATED_UPLOADED_AT);

        restEvidenceMockMvc
            .perform(
                patch(ENTITY_API_URL_ID, partialUpdatedEvidence.getId())
                    .contentType("application/merge-patch+json")
                    .content(om.writeValueAsBytes(partialUpdatedEvidence))
            )
            .andExpect(status().isOk());

        // Validate the Evidence in the database

        assertSameRepositoryCount(databaseSizeBeforeUpdate);
        assertEvidenceUpdatableFieldsEquals(partialUpdatedEvidence, getPersistedEvidence(partialUpdatedEvidence));
    }

    @Test
    @Transactional
    void patchNonExistingEvidence() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        evidence.setId(longCount.incrementAndGet());

        // If the entity doesn't have an ID, it will throw BadRequestAlertException
        restEvidenceMockMvc
            .perform(
                patch(ENTITY_API_URL_ID, evidence.getId())
                    .contentType("application/merge-patch+json")
                    .content(om.writeValueAsBytes(evidence))
            )
            .andExpect(status().isBadRequest());

        // Validate the Evidence in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void patchWithIdMismatchEvidence() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        evidence.setId(longCount.incrementAndGet());

        // If url ID doesn't match entity ID, it will throw BadRequestAlertException
        restEvidenceMockMvc
            .perform(
                patch(ENTITY_API_URL_ID, longCount.incrementAndGet())
                    .contentType("application/merge-patch+json")
                    .content(om.writeValueAsBytes(evidence))
            )
            .andExpect(status().isBadRequest());

        // Validate the Evidence in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void patchWithMissingIdPathParamEvidence() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        evidence.setId(longCount.incrementAndGet());

        // If url ID doesn't match entity ID, it will throw BadRequestAlertException
        restEvidenceMockMvc
            .perform(patch(ENTITY_API_URL).contentType("application/merge-patch+json").content(om.writeValueAsBytes(evidence)))
            .andExpect(status().isMethodNotAllowed());

        // Validate the Evidence in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void deleteEvidence() throws Exception {
        // Initialize the database
        insertedEvidence = evidenceRepository.saveAndFlush(evidence);

        long databaseSizeBeforeDelete = getRepositoryCount();

        // Delete the evidence
        restEvidenceMockMvc
            .perform(delete(ENTITY_API_URL_ID, evidence.getId()).accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isNoContent());

        // Validate the database contains one less item
        assertDecrementedRepositoryCount(databaseSizeBeforeDelete);
    }

    protected long getRepositoryCount() {
        return evidenceRepository.count();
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

    protected Evidence getPersistedEvidence(Evidence evidence) {
        return evidenceRepository.findById(evidence.getId()).orElseThrow();
    }

    protected void assertPersistedEvidenceToMatchAllProperties(Evidence expectedEvidence) {
        assertEvidenceAllPropertiesEquals(expectedEvidence, getPersistedEvidence(expectedEvidence));
    }

    protected void assertPersistedEvidenceToMatchUpdatableProperties(Evidence expectedEvidence) {
        assertEvidenceAllUpdatablePropertiesEquals(expectedEvidence, getPersistedEvidence(expectedEvidence));
    }
}
