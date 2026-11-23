package com.example.claimsdesk.web.rest;

import com.example.claimsdesk.domain.Evidence;
import com.example.claimsdesk.repository.EvidenceRepository;
import com.example.claimsdesk.service.EvidenceService;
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
 * REST controller for managing {@link com.example.claimsdesk.domain.Evidence}.
 */
@RestController
@RequestMapping("/api/evidences")
public class EvidenceResource {

    private static final Logger LOG = LoggerFactory.getLogger(EvidenceResource.class);

    private static final String ENTITY_NAME = "evidence";

    @Value("${jhipster.clientApp.name:claimsdesk}")
    private String applicationName;

    private final EvidenceService evidenceService;

    private final EvidenceRepository evidenceRepository;

    public EvidenceResource(EvidenceService evidenceService, EvidenceRepository evidenceRepository) {
        this.evidenceService = evidenceService;
        this.evidenceRepository = evidenceRepository;
    }

    /**
     * {@code POST  /evidences} : Create a new evidence.
     *
     * @param evidence the evidence to create.
     * @return the {@link ResponseEntity} with status {@code 201 (Created)} and with body the new evidence, or with status {@code 400 (Bad Request)} if the evidence already has an ID.
     * @throws URISyntaxException if the Location URI syntax is incorrect.
     */
    @PostMapping("")
    public ResponseEntity<Evidence> createEvidence(@Valid @RequestBody Evidence evidence) throws URISyntaxException {
        LOG.debug("REST request to save Evidence : {}", evidence);
        if (evidence.getId() != null) {
            throw new BadRequestAlertException("A new evidence cannot already have an ID", ENTITY_NAME, "idexists");
        }
        evidence = evidenceService.save(evidence);
        return ResponseEntity.created(new URI("/api/evidences/" + evidence.getId()))
            .headers(HeaderUtil.createEntityCreationAlert(applicationName, false, ENTITY_NAME, evidence.getId().toString()))
            .body(evidence);
    }

    /**
     * {@code PUT  /evidences/:id} : Updates an existing evidence.
     *
     * @param id the id of the evidence to save.
     * @param evidence the evidence to update.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the updated evidence,
     * or with status {@code 400 (Bad Request)} if the evidence is not valid,
     * or with status {@code 500 (Internal Server Error)} if the evidence couldn't be updated.
     * @throws URISyntaxException if the Location URI syntax is incorrect.
     */
    @PutMapping("/{id}")
    public ResponseEntity<Evidence> updateEvidence(
        @PathVariable(value = "id", required = false) final Long id,
        @Valid @RequestBody Evidence evidence
    ) throws URISyntaxException {
        LOG.debug("REST request to update Evidence : {}, {}", id, evidence);
        if (evidence.getId() == null) {
            throw new BadRequestAlertException("Invalid id", ENTITY_NAME, "idnull");
        }
        if (!Objects.equals(id, evidence.getId())) {
            throw new BadRequestAlertException("Invalid ID", ENTITY_NAME, "idinvalid");
        }

        if (!evidenceRepository.existsById(id)) {
            throw new BadRequestAlertException("Entity not found", ENTITY_NAME, "idnotfound");
        }

        evidence = evidenceService.update(evidence);
        return ResponseEntity.ok()
            .headers(HeaderUtil.createEntityUpdateAlert(applicationName, false, ENTITY_NAME, evidence.getId().toString()))
            .body(evidence);
    }

    /**
     * {@code PATCH  /evidences/:id} : Partial updates given fields of an existing evidence, field will ignore if it is null
     *
     * @param id the id of the evidence to save.
     * @param evidence the evidence to update.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the updated evidence,
     * or with status {@code 400 (Bad Request)} if the evidence is not valid,
     * or with status {@code 404 (Not Found)} if the evidence is not found,
     * or with status {@code 500 (Internal Server Error)} if the evidence couldn't be updated.
     * @throws URISyntaxException if the Location URI syntax is incorrect.
     */
    @PatchMapping(value = "/{id}", consumes = { "application/json", "application/merge-patch+json" })
    public ResponseEntity<Evidence> partialUpdateEvidence(
        @PathVariable(value = "id", required = false) final Long id,
        @NotNull @RequestBody Evidence evidence
    ) throws URISyntaxException {
        LOG.debug("REST request to partially update Evidence : {}, {}", id, evidence);
        if (evidence.getId() == null) {
            throw new BadRequestAlertException("Invalid id", ENTITY_NAME, "idnull");
        }
        if (!Objects.equals(id, evidence.getId())) {
            throw new BadRequestAlertException("Invalid ID", ENTITY_NAME, "idinvalid");
        }

        if (!evidenceRepository.existsById(id)) {
            throw new BadRequestAlertException("Entity not found", ENTITY_NAME, "idnotfound");
        }

        Optional<Evidence> result = evidenceService.partialUpdate(evidence);

        return ResponseUtil.wrapOrNotFound(
            result,
            HeaderUtil.createEntityUpdateAlert(applicationName, false, ENTITY_NAME, evidence.getId().toString())
        );
    }

    /**
     * {@code GET  /evidences} : get all the Evidences.
     *
     * @param eagerload flag to eager load entities from relationships (This is applicable for many-to-many).
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and the list of Evidences in body.
     */
    @GetMapping("")
    public List<Evidence> getAllEvidences(@RequestParam(name = "eagerload", required = false, defaultValue = "true") boolean eagerload) {
        LOG.debug("REST request to get all Evidences");
        if (eagerload) {
            return evidenceService.findAllWithEagerRelationships();
        } else {
            return evidenceService.findAll();
        }
    }

    /**
     * {@code GET  /evidences/:id} : get the "id" evidence.
     *
     * @param id the id of the evidence to retrieve.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the evidence, or with status {@code 404 (Not Found)}.
     */
    @GetMapping("/{id}")
    public ResponseEntity<Evidence> getEvidence(@PathVariable("id") Long id) {
        LOG.debug("REST request to get Evidence : {}", id);
        Optional<Evidence> evidence = evidenceService.findOne(id);
        return ResponseUtil.wrapOrNotFound(evidence);
    }

    /**
     * {@code DELETE  /evidences/:id} : delete the "id" evidence.
     *
     * @param id the id of the evidence to delete.
     * @return the {@link ResponseEntity} with status {@code 204 (NO_CONTENT)}.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteEvidence(@PathVariable("id") Long id) {
        LOG.debug("REST request to delete Evidence : {}", id);
        evidenceService.delete(id);
        return ResponseEntity.noContent()
            .headers(HeaderUtil.createEntityDeletionAlert(applicationName, false, ENTITY_NAME, id.toString()))
            .build();
    }
}
