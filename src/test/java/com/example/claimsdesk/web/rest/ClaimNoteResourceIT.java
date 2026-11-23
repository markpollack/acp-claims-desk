package com.example.claimsdesk.web.rest;

import static com.example.claimsdesk.domain.ClaimNoteAsserts.*;
import static com.example.claimsdesk.web.rest.TestUtil.createUpdateProxyForBean;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.example.claimsdesk.IntegrationTest;
import com.example.claimsdesk.domain.Claim;
import com.example.claimsdesk.domain.ClaimNote;
import com.example.claimsdesk.domain.enumeration.NoteKind;
import com.example.claimsdesk.repository.ClaimNoteRepository;
import com.example.claimsdesk.security.AuthoritiesConstants;
import com.example.claimsdesk.service.ClaimNoteService;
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
 * Integration tests for the {@link ClaimNoteResource} REST controller.
 */
@IntegrationTest
@ExtendWith(MockitoExtension.class)
@AutoConfigureMockMvc
@WithMockUser(authorities = AuthoritiesConstants.SUPERVISOR)
class ClaimNoteResourceIT {

    private static final String DEFAULT_AUTHOR = "AAAAAAAAAA";
    private static final String UPDATED_AUTHOR = "BBBBBBBBBB";

    private static final NoteKind DEFAULT_KIND = NoteKind.NOTE;
    private static final NoteKind UPDATED_KIND = NoteKind.AGENT_SUMMARY;

    private static final String DEFAULT_BODY = "AAAAAAAAAA";
    private static final String UPDATED_BODY = "BBBBBBBBBB";

    private static final Instant DEFAULT_CREATED_AT = Instant.ofEpochMilli(0L);
    private static final Instant UPDATED_CREATED_AT = Instant.ofEpochMilli(1702222939706L);

    private static final String ENTITY_API_URL = "/api/claim-notes";
    private static final String ENTITY_API_URL_ID = ENTITY_API_URL + "/{id}";

    private static final Random random = new Random();
    private static final AtomicLong longCount = new AtomicLong(random.nextInt() + 2L * Integer.MAX_VALUE);

    @Autowired
    private ObjectMapper om;

    @Autowired
    private ClaimNoteRepository claimNoteRepository;

    @Mock
    private ClaimNoteRepository claimNoteRepositoryMock;

    @Mock
    private ClaimNoteService claimNoteServiceMock;

    @Autowired
    private EntityManager em;

    @Autowired
    private MockMvc restClaimNoteMockMvc;

    private ClaimNote claimNote;

    private ClaimNote insertedClaimNote;

    /**
     * Create an entity for this test.
     *
     * This is a static method, as tests for other entities might also need it,
     * if they test an entity which requires the current entity.
     */
    public static ClaimNote createEntity(EntityManager em) {
        ClaimNote claimNote = new ClaimNote().author(DEFAULT_AUTHOR).kind(DEFAULT_KIND).body(DEFAULT_BODY).createdAt(DEFAULT_CREATED_AT);
        // Add required entity
        Claim claim;
        if (TestUtil.findAll(em, Claim.class).isEmpty()) {
            claim = ClaimResourceIT.createEntity(em);
            em.persist(claim);
            em.flush();
        } else {
            claim = TestUtil.findAll(em, Claim.class).getFirst();
        }
        claimNote.setClaim(claim);
        return claimNote;
    }

    /**
     * Create an updated entity for this test.
     *
     * This is a static method, as tests for other entities might also need it,
     * if they test an entity which requires the current entity.
     */
    public static ClaimNote createUpdatedEntity(EntityManager em) {
        ClaimNote updatedClaimNote = new ClaimNote()
            .author(UPDATED_AUTHOR)
            .kind(UPDATED_KIND)
            .body(UPDATED_BODY)
            .createdAt(UPDATED_CREATED_AT);
        // Add required entity
        Claim claim;
        if (TestUtil.findAll(em, Claim.class).isEmpty()) {
            claim = ClaimResourceIT.createUpdatedEntity(em);
            em.persist(claim);
            em.flush();
        } else {
            claim = TestUtil.findAll(em, Claim.class).getFirst();
        }
        updatedClaimNote.setClaim(claim);
        return updatedClaimNote;
    }

    @BeforeEach
    void initTest() {
        claimNote = createEntity(em);
    }

    @AfterEach
    void cleanup() {
        if (insertedClaimNote != null) {
            claimNoteRepository.delete(insertedClaimNote);
            insertedClaimNote = null;
        }
    }

    @Test
    @Transactional
    void createClaimNote() throws Exception {
        long databaseSizeBeforeCreate = getRepositoryCount();
        // Create the ClaimNote
        var returnedClaimNote = om.readValue(
            restClaimNoteMockMvc
                .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(claimNote)))
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString(),
            ClaimNote.class
        );

        // Validate the ClaimNote in the database
        assertIncrementedRepositoryCount(databaseSizeBeforeCreate);
        assertClaimNoteUpdatableFieldsEquals(returnedClaimNote, getPersistedClaimNote(returnedClaimNote));

        insertedClaimNote = returnedClaimNote;
    }

    @Test
    @Transactional
    void createClaimNoteWithExistingId() throws Exception {
        // Create the ClaimNote with an existing ID
        claimNote.setId(1L);

        long databaseSizeBeforeCreate = getRepositoryCount();

        // An entity with an existing ID cannot be created, so this API call must fail
        restClaimNoteMockMvc
            .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(claimNote)))
            .andExpect(status().isBadRequest());

        // Validate the ClaimNote in the database
        assertSameRepositoryCount(databaseSizeBeforeCreate);
    }

    @Test
    @Transactional
    void checkAuthorIsRequired() throws Exception {
        long databaseSizeBeforeTest = getRepositoryCount();
        // set the field null
        claimNote.setAuthor(null);

        // Create the ClaimNote, which fails.

        restClaimNoteMockMvc
            .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(claimNote)))
            .andExpect(status().isBadRequest());

        assertSameRepositoryCount(databaseSizeBeforeTest);
    }

    @Test
    @Transactional
    void checkKindIsRequired() throws Exception {
        long databaseSizeBeforeTest = getRepositoryCount();
        // set the field null
        claimNote.setKind(null);

        // Create the ClaimNote, which fails.

        restClaimNoteMockMvc
            .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(claimNote)))
            .andExpect(status().isBadRequest());

        assertSameRepositoryCount(databaseSizeBeforeTest);
    }

    @Test
    @Transactional
    void checkCreatedAtIsRequired() throws Exception {
        long databaseSizeBeforeTest = getRepositoryCount();
        // set the field null
        claimNote.setCreatedAt(null);

        // Create the ClaimNote, which fails.

        restClaimNoteMockMvc
            .perform(post(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(claimNote)))
            .andExpect(status().isBadRequest());

        assertSameRepositoryCount(databaseSizeBeforeTest);
    }

    @Test
    @Transactional
    void getAllClaimNotes() throws Exception {
        // Initialize the database
        insertedClaimNote = claimNoteRepository.saveAndFlush(claimNote);

        // Get all the claimNoteList
        restClaimNoteMockMvc
            .perform(get(ENTITY_API_URL + "?sort=id,desc"))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON_VALUE))
            .andExpect(jsonPath("$.[*].id").value(hasItem(claimNote.getId().intValue())))
            .andExpect(jsonPath("$.[*].author").value(hasItem(DEFAULT_AUTHOR)))
            .andExpect(jsonPath("$.[*].kind").value(hasItem(DEFAULT_KIND.toString())))
            .andExpect(jsonPath("$.[*].body").value(hasItem(DEFAULT_BODY)))
            .andExpect(jsonPath("$.[*].createdAt").value(hasItem(DEFAULT_CREATED_AT.toString())));
    }

    @SuppressWarnings({ "unchecked" })
    void getAllClaimNotesWithEagerRelationshipsIsEnabled() throws Exception {
        when(claimNoteServiceMock.findAllWithEagerRelationships()).thenReturn(new ArrayList<>());

        restClaimNoteMockMvc.perform(get(ENTITY_API_URL + "?eagerload=true")).andExpect(status().isOk());

        verify(claimNoteServiceMock, times(1)).findAllWithEagerRelationships();
    }

    @SuppressWarnings({ "unchecked" })
    void getAllClaimNotesWithEagerRelationshipsIsNotEnabled() throws Exception {
        when(claimNoteServiceMock.findAllWithEagerRelationships()).thenReturn(new ArrayList<>());

        restClaimNoteMockMvc.perform(get(ENTITY_API_URL + "?eagerload=false")).andExpect(status().isOk());
        verify(claimNoteRepositoryMock, times(1)).findAll(any(Pageable.class));
    }

    @Test
    @Transactional
    void getClaimNote() throws Exception {
        // Initialize the database
        insertedClaimNote = claimNoteRepository.saveAndFlush(claimNote);

        // Get the claimNote
        restClaimNoteMockMvc
            .perform(get(ENTITY_API_URL_ID, claimNote.getId()))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.APPLICATION_JSON_VALUE))
            .andExpect(jsonPath("$.id").value(claimNote.getId().intValue()))
            .andExpect(jsonPath("$.author").value(DEFAULT_AUTHOR))
            .andExpect(jsonPath("$.kind").value(DEFAULT_KIND.toString()))
            .andExpect(jsonPath("$.body").value(DEFAULT_BODY))
            .andExpect(jsonPath("$.createdAt").value(DEFAULT_CREATED_AT.toString()));
    }

    @Test
    @Transactional
    void getNonExistingClaimNote() throws Exception {
        // Get the claimNote
        restClaimNoteMockMvc.perform(get(ENTITY_API_URL_ID, Long.MAX_VALUE)).andExpect(status().isNotFound());
    }

    @Test
    @Transactional
    void putExistingClaimNote() throws Exception {
        // Initialize the database
        insertedClaimNote = claimNoteRepository.saveAndFlush(claimNote);

        long databaseSizeBeforeUpdate = getRepositoryCount();

        // Update the claimNote
        ClaimNote updatedClaimNote = claimNoteRepository.findById(claimNote.getId()).orElseThrow();
        // Disconnect from session so that the updates on updatedClaimNote are not directly saved in db
        em.detach(updatedClaimNote);
        updatedClaimNote.author(UPDATED_AUTHOR).kind(UPDATED_KIND).body(UPDATED_BODY).createdAt(UPDATED_CREATED_AT);

        restClaimNoteMockMvc
            .perform(
                put(ENTITY_API_URL_ID, updatedClaimNote.getId())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(om.writeValueAsBytes(updatedClaimNote))
            )
            .andExpect(status().isOk());

        // Validate the ClaimNote in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
        assertPersistedClaimNoteToMatchAllProperties(updatedClaimNote);
    }

    @Test
    @Transactional
    void putNonExistingClaimNote() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        claimNote.setId(longCount.incrementAndGet());

        // If the entity doesn't have an ID, it will throw BadRequestAlertException
        restClaimNoteMockMvc
            .perform(
                put(ENTITY_API_URL_ID, claimNote.getId()).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(claimNote))
            )
            .andExpect(status().isBadRequest());

        // Validate the ClaimNote in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void putWithIdMismatchClaimNote() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        claimNote.setId(longCount.incrementAndGet());

        // If url ID doesn't match entity ID, it will throw BadRequestAlertException
        restClaimNoteMockMvc
            .perform(
                put(ENTITY_API_URL_ID, longCount.incrementAndGet())
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(om.writeValueAsBytes(claimNote))
            )
            .andExpect(status().isBadRequest());

        // Validate the ClaimNote in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void putWithMissingIdPathParamClaimNote() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        claimNote.setId(longCount.incrementAndGet());

        // If url ID doesn't match entity ID, it will throw BadRequestAlertException
        restClaimNoteMockMvc
            .perform(put(ENTITY_API_URL).contentType(MediaType.APPLICATION_JSON).content(om.writeValueAsBytes(claimNote)))
            .andExpect(status().isMethodNotAllowed());

        // Validate the ClaimNote in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void partialUpdateClaimNoteWithPatch() throws Exception {
        // Initialize the database
        insertedClaimNote = claimNoteRepository.saveAndFlush(claimNote);

        long databaseSizeBeforeUpdate = getRepositoryCount();

        // Update the claimNote using partial update
        ClaimNote partialUpdatedClaimNote = new ClaimNote();
        partialUpdatedClaimNote.setId(claimNote.getId());

        partialUpdatedClaimNote.body(UPDATED_BODY);

        restClaimNoteMockMvc
            .perform(
                patch(ENTITY_API_URL_ID, partialUpdatedClaimNote.getId())
                    .contentType("application/merge-patch+json")
                    .content(om.writeValueAsBytes(partialUpdatedClaimNote))
            )
            .andExpect(status().isOk());

        // Validate the ClaimNote in the database

        assertSameRepositoryCount(databaseSizeBeforeUpdate);
        assertClaimNoteUpdatableFieldsEquals(
            createUpdateProxyForBean(partialUpdatedClaimNote, claimNote),
            getPersistedClaimNote(claimNote)
        );
    }

    @Test
    @Transactional
    void fullUpdateClaimNoteWithPatch() throws Exception {
        // Initialize the database
        insertedClaimNote = claimNoteRepository.saveAndFlush(claimNote);

        long databaseSizeBeforeUpdate = getRepositoryCount();

        // Update the claimNote using partial update
        ClaimNote partialUpdatedClaimNote = new ClaimNote();
        partialUpdatedClaimNote.setId(claimNote.getId());

        partialUpdatedClaimNote.author(UPDATED_AUTHOR).kind(UPDATED_KIND).body(UPDATED_BODY).createdAt(UPDATED_CREATED_AT);

        restClaimNoteMockMvc
            .perform(
                patch(ENTITY_API_URL_ID, partialUpdatedClaimNote.getId())
                    .contentType("application/merge-patch+json")
                    .content(om.writeValueAsBytes(partialUpdatedClaimNote))
            )
            .andExpect(status().isOk());

        // Validate the ClaimNote in the database

        assertSameRepositoryCount(databaseSizeBeforeUpdate);
        assertClaimNoteUpdatableFieldsEquals(partialUpdatedClaimNote, getPersistedClaimNote(partialUpdatedClaimNote));
    }

    @Test
    @Transactional
    void patchNonExistingClaimNote() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        claimNote.setId(longCount.incrementAndGet());

        // If the entity doesn't have an ID, it will throw BadRequestAlertException
        restClaimNoteMockMvc
            .perform(
                patch(ENTITY_API_URL_ID, claimNote.getId())
                    .contentType("application/merge-patch+json")
                    .content(om.writeValueAsBytes(claimNote))
            )
            .andExpect(status().isBadRequest());

        // Validate the ClaimNote in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void patchWithIdMismatchClaimNote() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        claimNote.setId(longCount.incrementAndGet());

        // If url ID doesn't match entity ID, it will throw BadRequestAlertException
        restClaimNoteMockMvc
            .perform(
                patch(ENTITY_API_URL_ID, longCount.incrementAndGet())
                    .contentType("application/merge-patch+json")
                    .content(om.writeValueAsBytes(claimNote))
            )
            .andExpect(status().isBadRequest());

        // Validate the ClaimNote in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void patchWithMissingIdPathParamClaimNote() throws Exception {
        long databaseSizeBeforeUpdate = getRepositoryCount();
        claimNote.setId(longCount.incrementAndGet());

        // If url ID doesn't match entity ID, it will throw BadRequestAlertException
        restClaimNoteMockMvc
            .perform(patch(ENTITY_API_URL).contentType("application/merge-patch+json").content(om.writeValueAsBytes(claimNote)))
            .andExpect(status().isMethodNotAllowed());

        // Validate the ClaimNote in the database
        assertSameRepositoryCount(databaseSizeBeforeUpdate);
    }

    @Test
    @Transactional
    void deleteClaimNote() throws Exception {
        // Initialize the database
        insertedClaimNote = claimNoteRepository.saveAndFlush(claimNote);

        long databaseSizeBeforeDelete = getRepositoryCount();

        // Delete the claimNote
        restClaimNoteMockMvc
            .perform(delete(ENTITY_API_URL_ID, claimNote.getId()).accept(MediaType.APPLICATION_JSON))
            .andExpect(status().isNoContent());

        // Validate the database contains one less item
        assertDecrementedRepositoryCount(databaseSizeBeforeDelete);
    }

    protected long getRepositoryCount() {
        return claimNoteRepository.count();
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

    protected ClaimNote getPersistedClaimNote(ClaimNote claimNote) {
        return claimNoteRepository.findById(claimNote.getId()).orElseThrow();
    }

    protected void assertPersistedClaimNoteToMatchAllProperties(ClaimNote expectedClaimNote) {
        assertClaimNoteAllPropertiesEquals(expectedClaimNote, getPersistedClaimNote(expectedClaimNote));
    }

    protected void assertPersistedClaimNoteToMatchUpdatableProperties(ClaimNote expectedClaimNote) {
        assertClaimNoteAllUpdatablePropertiesEquals(expectedClaimNote, getPersistedClaimNote(expectedClaimNote));
    }
}
