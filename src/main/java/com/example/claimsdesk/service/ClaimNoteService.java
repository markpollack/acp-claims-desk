package com.example.claimsdesk.service;

import com.example.claimsdesk.domain.ClaimNote;
import com.example.claimsdesk.repository.ClaimNoteRepository;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service Implementation for managing {@link com.example.claimsdesk.domain.ClaimNote}.
 */
@Service
@Transactional
public class ClaimNoteService {

    private static final Logger LOG = LoggerFactory.getLogger(ClaimNoteService.class);

    private final ClaimNoteRepository claimNoteRepository;

    public ClaimNoteService(ClaimNoteRepository claimNoteRepository) {
        this.claimNoteRepository = claimNoteRepository;
    }

    /**
     * Save a claimNote.
     *
     * @param claimNote the entity to save.
     * @return the persisted entity.
     */
    public ClaimNote save(ClaimNote claimNote) {
        LOG.debug("Request to save ClaimNote : {}", claimNote);
        return claimNoteRepository.save(claimNote);
    }

    /**
     * Update a claimNote.
     *
     * @param claimNote the entity to save.
     * @return the persisted entity.
     */
    public ClaimNote update(ClaimNote claimNote) {
        LOG.debug("Request to update ClaimNote : {}", claimNote);
        return claimNoteRepository.save(claimNote);
    }

    /**
     * Partially update a claimNote.
     *
     * @param claimNote the entity to update partially.
     * @return the persisted entity.
     */
    public Optional<ClaimNote> partialUpdate(ClaimNote claimNote) {
        LOG.debug("Request to partially update ClaimNote : {}", claimNote);

        return claimNoteRepository
            .findById(claimNote.getId())
            .map(existingClaimNote -> {
                updateIfPresent(existingClaimNote::setAuthor, claimNote.getAuthor());
                updateIfPresent(existingClaimNote::setKind, claimNote.getKind());
                updateIfPresent(existingClaimNote::setBody, claimNote.getBody());
                updateIfPresent(existingClaimNote::setCreatedAt, claimNote.getCreatedAt());

                return existingClaimNote;
            })
            .map(claimNoteRepository::save);
    }

    /**
     * Get all the claimNotes.
     *
     * @return the list of entities.
     */
    @Transactional(readOnly = true)
    public List<ClaimNote> findAll() {
        LOG.debug("Request to get all ClaimNotes");
        return claimNoteRepository.findAll();
    }

    /**
     * Get all the claimNotes with eager load of many-to-many relationships.
     *
     * @return the list of entities.
     */
    public List<ClaimNote> findAllWithEagerRelationships() {
        return claimNoteRepository.findAllWithEagerRelationships();
    }

    /**
     * Get one claimNote by id.
     *
     * @param id the id of the entity.
     * @return the entity.
     */
    @Transactional(readOnly = true)
    public Optional<ClaimNote> findOne(Long id) {
        LOG.debug("Request to get ClaimNote : {}", id);
        return claimNoteRepository.findOneWithEagerRelationships(id);
    }

    /**
     * Delete the claimNote by id.
     *
     * @param id the id of the entity.
     */
    public void delete(Long id) {
        LOG.debug("Request to delete ClaimNote : {}", id);
        claimNoteRepository.deleteById(id);
    }

    private <T> void updateIfPresent(Consumer<T> setter, T value) {
        if (value != null) {
            setter.accept(value);
        }
    }
}
