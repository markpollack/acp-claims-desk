package com.example.claimsdesk.service;

import com.example.claimsdesk.domain.Evidence;
import com.example.claimsdesk.repository.EvidenceRepository;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service Implementation for managing {@link com.example.claimsdesk.domain.Evidence}.
 */
@Service
@Transactional
public class EvidenceService {

    private static final Logger LOG = LoggerFactory.getLogger(EvidenceService.class);

    private final EvidenceRepository evidenceRepository;

    public EvidenceService(EvidenceRepository evidenceRepository) {
        this.evidenceRepository = evidenceRepository;
    }

    /**
     * Save a evidence.
     *
     * @param evidence the entity to save.
     * @return the persisted entity.
     */
    public Evidence save(Evidence evidence) {
        LOG.debug("Request to save Evidence : {}", evidence);
        return evidenceRepository.save(evidence);
    }

    /**
     * Update a evidence.
     *
     * @param evidence the entity to save.
     * @return the persisted entity.
     */
    public Evidence update(Evidence evidence) {
        LOG.debug("Request to update Evidence : {}", evidence);
        return evidenceRepository.save(evidence);
    }

    /**
     * Partially update a evidence.
     *
     * @param evidence the entity to update partially.
     * @return the persisted entity.
     */
    public Optional<Evidence> partialUpdate(Evidence evidence) {
        LOG.debug("Request to partially update Evidence : {}", evidence);

        return evidenceRepository
            .findById(evidence.getId())
            .map(existingEvidence -> {
                updateIfPresent(existingEvidence::setKind, evidence.getKind());
                updateIfPresent(existingEvidence::setFileName, evidence.getFileName());
                updateIfPresent(existingEvidence::setDescription, evidence.getDescription());
                updateIfPresent(existingEvidence::setUploadedAt, evidence.getUploadedAt());

                return existingEvidence;
            })
            .map(evidenceRepository::save);
    }

    /**
     * Get all the evidences.
     *
     * @return the list of entities.
     */
    @Transactional(readOnly = true)
    public List<Evidence> findAll() {
        LOG.debug("Request to get all Evidences");
        return evidenceRepository.findAll();
    }

    /**
     * Get all the evidences with eager load of many-to-many relationships.
     *
     * @return the list of entities.
     */
    public List<Evidence> findAllWithEagerRelationships() {
        return evidenceRepository.findAllWithEagerRelationships();
    }

    /**
     * Get one evidence by id.
     *
     * @param id the id of the entity.
     * @return the entity.
     */
    @Transactional(readOnly = true)
    public Optional<Evidence> findOne(Long id) {
        LOG.debug("Request to get Evidence : {}", id);
        return evidenceRepository.findOneWithEagerRelationships(id);
    }

    /**
     * Delete the evidence by id.
     *
     * @param id the id of the entity.
     */
    public void delete(Long id) {
        LOG.debug("Request to delete Evidence : {}", id);
        evidenceRepository.deleteById(id);
    }

    private <T> void updateIfPresent(Consumer<T> setter, T value) {
        if (value != null) {
            setter.accept(value);
        }
    }
}
