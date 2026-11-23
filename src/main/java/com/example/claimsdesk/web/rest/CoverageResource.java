package com.example.claimsdesk.web.rest;

import com.example.claimsdesk.domain.Coverage;
import com.example.claimsdesk.repository.CoverageRepository;
import com.example.claimsdesk.service.CoverageService;
import com.example.claimsdesk.web.rest.errors.BadRequestAlertException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tech.jhipster.web.util.HeaderUtil;
import tech.jhipster.web.util.ResponseUtil;

/**
 * REST controller for managing {@link com.example.claimsdesk.domain.Coverage}.
 */
@RestController
@RequestMapping("/api/coverages")
public class CoverageResource {

    private static final Logger LOG = LoggerFactory.getLogger(CoverageResource.class);

    private static final String ENTITY_NAME = "coverage";

    @Value("${jhipster.clientApp.name:claimsdesk}")
    private String applicationName;

    private final CoverageService coverageService;

    private final CoverageRepository coverageRepository;

    public CoverageResource(CoverageService coverageService, CoverageRepository coverageRepository) {
        this.coverageService = coverageService;
        this.coverageRepository = coverageRepository;
    }

    /**
     * {@code POST  /coverages} : Create a new coverage.
     *
     * @param coverage the coverage to create.
     * @return the {@link ResponseEntity} with status {@code 201 (Created)} and with body the new coverage, or with status {@code 400 (Bad Request)} if the coverage already has an ID.
     * @throws URISyntaxException if the Location URI syntax is incorrect.
     */
    @PostMapping("")
    public ResponseEntity<Coverage> createCoverage(@Valid @RequestBody Coverage coverage) throws URISyntaxException {
        LOG.debug("REST request to save Coverage : {}", coverage);
        if (coverage.getId() != null) {
            throw new BadRequestAlertException("A new coverage cannot already have an ID", ENTITY_NAME, "idexists");
        }
        coverage = coverageService.save(coverage);
        return ResponseEntity.created(new URI("/api/coverages/" + coverage.getId()))
            .headers(HeaderUtil.createEntityCreationAlert(applicationName, false, ENTITY_NAME, coverage.getId().toString()))
            .body(coverage);
    }

    /**
     * {@code PUT  /coverages/:id} : Updates an existing coverage.
     *
     * @param id the id of the coverage to save.
     * @param coverage the coverage to update.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the updated coverage,
     * or with status {@code 400 (Bad Request)} if the coverage is not valid,
     * or with status {@code 500 (Internal Server Error)} if the coverage couldn't be updated.
     * @throws URISyntaxException if the Location URI syntax is incorrect.
     */
    @PutMapping("/{id}")
    public ResponseEntity<Coverage> updateCoverage(
        @PathVariable(value = "id", required = false) final Long id,
        @Valid @RequestBody Coverage coverage
    ) throws URISyntaxException {
        LOG.debug("REST request to update Coverage : {}, {}", id, coverage);
        if (coverage.getId() == null) {
            throw new BadRequestAlertException("Invalid id", ENTITY_NAME, "idnull");
        }
        if (!Objects.equals(id, coverage.getId())) {
            throw new BadRequestAlertException("Invalid ID", ENTITY_NAME, "idinvalid");
        }

        if (!coverageRepository.existsById(id)) {
            throw new BadRequestAlertException("Entity not found", ENTITY_NAME, "idnotfound");
        }

        coverage = coverageService.update(coverage);
        return ResponseEntity.ok()
            .headers(HeaderUtil.createEntityUpdateAlert(applicationName, false, ENTITY_NAME, coverage.getId().toString()))
            .body(coverage);
    }

    /**
     * {@code PATCH  /coverages/:id} : Partial updates given fields of an existing coverage, field will ignore if it is null
     *
     * @param id the id of the coverage to save.
     * @param coverage the coverage to update.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the updated coverage,
     * or with status {@code 400 (Bad Request)} if the coverage is not valid,
     * or with status {@code 404 (Not Found)} if the coverage is not found,
     * or with status {@code 500 (Internal Server Error)} if the coverage couldn't be updated.
     * @throws URISyntaxException if the Location URI syntax is incorrect.
     */
    @PatchMapping(value = "/{id}", consumes = { "application/json", "application/merge-patch+json" })
    public ResponseEntity<Coverage> partialUpdateCoverage(
        @PathVariable(value = "id", required = false) final Long id,
        @NotNull @RequestBody Coverage coverage
    ) throws URISyntaxException {
        LOG.debug("REST request to partially update Coverage : {}, {}", id, coverage);
        if (coverage.getId() == null) {
            throw new BadRequestAlertException("Invalid id", ENTITY_NAME, "idnull");
        }
        if (!Objects.equals(id, coverage.getId())) {
            throw new BadRequestAlertException("Invalid ID", ENTITY_NAME, "idinvalid");
        }

        if (!coverageRepository.existsById(id)) {
            throw new BadRequestAlertException("Entity not found", ENTITY_NAME, "idnotfound");
        }

        Optional<Coverage> result = coverageService.partialUpdate(coverage);

        return ResponseUtil.wrapOrNotFound(
            result,
            HeaderUtil.createEntityUpdateAlert(applicationName, false, ENTITY_NAME, coverage.getId().toString())
        );
    }

    /**
     * {@code GET  /coverages} : get all the Coverages.
     *
     * @param eagerload flag to eager load entities from relationships (This is applicable for many-to-many).
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and the list of Coverages in body.
     */
    @GetMapping("")
    public List<Coverage> getAllCoverages(@RequestParam(name = "eagerload", required = false, defaultValue = "true") boolean eagerload) {
        LOG.debug("REST request to get all Coverages");
        if (eagerload) {
            return coverageService.findAllWithEagerRelationships();
        } else {
            return coverageService.findAll();
        }
    }

    /**
     * {@code GET  /coverages/:id} : get the "id" coverage.
     *
     * @param id the id of the coverage to retrieve.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the coverage, or with status {@code 404 (Not Found)}.
     */
    @GetMapping("/{id}")
    public ResponseEntity<Coverage> getCoverage(@PathVariable("id") Long id) {
        LOG.debug("REST request to get Coverage : {}", id);
        Optional<Coverage> coverage = coverageService.findOne(id);
        return ResponseUtil.wrapOrNotFound(coverage);
    }

    /**
     * {@code DELETE  /coverages/:id} : delete the "id" coverage.
     *
     * @param id the id of the coverage to delete.
     * @return the {@link ResponseEntity} with status {@code 204 (NO_CONTENT)}.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteCoverage(@PathVariable("id") Long id) {
        LOG.debug("REST request to delete Coverage : {}", id);
        coverageService.delete(id);
        return ResponseEntity.noContent()
            .headers(HeaderUtil.createEntityDeletionAlert(applicationName, false, ENTITY_NAME, id.toString()))
            .build();
    }
}
