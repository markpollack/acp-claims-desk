package com.example.claimsdesk.service;

import com.example.claimsdesk.domain.Coverage;
import com.example.claimsdesk.repository.CoverageRepository;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service Implementation for managing {@link com.example.claimsdesk.domain.Coverage}.
 */
@Service
@Transactional
public class CoverageService {

    private static final Logger LOG = LoggerFactory.getLogger(CoverageService.class);

    private final CoverageRepository coverageRepository;

    public CoverageService(CoverageRepository coverageRepository) {
        this.coverageRepository = coverageRepository;
    }

    /**
     * Save a coverage.
     *
     * @param coverage the entity to save.
     * @return the persisted entity.
     */
    public Coverage save(Coverage coverage) {
        LOG.debug("Request to save Coverage : {}", coverage);
        return coverageRepository.save(coverage);
    }

    /**
     * Update a coverage.
     *
     * @param coverage the entity to save.
     * @return the persisted entity.
     */
    public Coverage update(Coverage coverage) {
        LOG.debug("Request to update Coverage : {}", coverage);
        return coverageRepository.save(coverage);
    }

    /**
     * Partially update a coverage.
     *
     * @param coverage the entity to update partially.
     * @return the persisted entity.
     */
    public Optional<Coverage> partialUpdate(Coverage coverage) {
        LOG.debug("Request to partially update Coverage : {}", coverage);

        return coverageRepository
            .findById(coverage.getId())
            .map(existingCoverage -> {
                updateIfPresent(existingCoverage::setPeril, coverage.getPeril());
                updateIfPresent(existingCoverage::setCoverageLimit, coverage.getCoverageLimit());

                return existingCoverage;
            })
            .map(coverageRepository::save);
    }

    /**
     * Get all the coverages.
     *
     * @return the list of entities.
     */
    @Transactional(readOnly = true)
    public List<Coverage> findAll() {
        LOG.debug("Request to get all Coverages");
        return coverageRepository.findAll();
    }

    /**
     * Get all the coverages with eager load of many-to-many relationships.
     *
     * @return the list of entities.
     */
    public List<Coverage> findAllWithEagerRelationships() {
        return coverageRepository.findAllWithEagerRelationships();
    }

    /**
     * Get one coverage by id.
     *
     * @param id the id of the entity.
     * @return the entity.
     */
    @Transactional(readOnly = true)
    public Optional<Coverage> findOne(Long id) {
        LOG.debug("Request to get Coverage : {}", id);
        return coverageRepository.findOneWithEagerRelationships(id);
    }

    /**
     * Delete the coverage by id.
     *
     * @param id the id of the entity.
     */
    public void delete(Long id) {
        LOG.debug("Request to delete Coverage : {}", id);
        coverageRepository.deleteById(id);
    }

    private <T> void updateIfPresent(Consumer<T> setter, T value) {
        if (value != null) {
            setter.accept(value);
        }
    }
}
