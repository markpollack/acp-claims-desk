package com.example.claimsdesk.web.rest;

import com.example.claimsdesk.domain.ClaimNote;
import com.example.claimsdesk.repository.ClaimNoteRepository;
import com.example.claimsdesk.service.ClaimNoteService;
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
 * REST controller for managing {@link com.example.claimsdesk.domain.ClaimNote}.
 */
@RestController
@RequestMapping("/api/claim-notes")
public class ClaimNoteResource {

    private static final Logger LOG = LoggerFactory.getLogger(ClaimNoteResource.class);

    private static final String ENTITY_NAME = "claimNote";

    @Value("${jhipster.clientApp.name:claimsdesk}")
    private String applicationName;

    private final ClaimNoteService claimNoteService;

    private final ClaimNoteRepository claimNoteRepository;

    public ClaimNoteResource(ClaimNoteService claimNoteService, ClaimNoteRepository claimNoteRepository) {
        this.claimNoteService = claimNoteService;
        this.claimNoteRepository = claimNoteRepository;
    }

    /**
     * {@code POST  /claim-notes} : Create a new claimNote.
     *
     * @param claimNote the claimNote to create.
     * @return the {@link ResponseEntity} with status {@code 201 (Created)} and with body the new claimNote, or with status {@code 400 (Bad Request)} if the claimNote already has an ID.
     * @throws URISyntaxException if the Location URI syntax is incorrect.
     */
    @PostMapping("")
    public ResponseEntity<ClaimNote> createClaimNote(@Valid @RequestBody ClaimNote claimNote) throws URISyntaxException {
        LOG.debug("REST request to save ClaimNote : {}", claimNote);
        if (claimNote.getId() != null) {
            throw new BadRequestAlertException("A new claimNote cannot already have an ID", ENTITY_NAME, "idexists");
        }
        claimNote = claimNoteService.save(claimNote);
        return ResponseEntity.created(new URI("/api/claim-notes/" + claimNote.getId()))
            .headers(HeaderUtil.createEntityCreationAlert(applicationName, false, ENTITY_NAME, claimNote.getId().toString()))
            .body(claimNote);
    }

    /**
     * {@code PUT  /claim-notes/:id} : Updates an existing claimNote.
     *
     * @param id the id of the claimNote to save.
     * @param claimNote the claimNote to update.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the updated claimNote,
     * or with status {@code 400 (Bad Request)} if the claimNote is not valid,
     * or with status {@code 500 (Internal Server Error)} if the claimNote couldn't be updated.
     * @throws URISyntaxException if the Location URI syntax is incorrect.
     */
    @PutMapping("/{id}")
    public ResponseEntity<ClaimNote> updateClaimNote(
        @PathVariable(value = "id", required = false) final Long id,
        @Valid @RequestBody ClaimNote claimNote
    ) throws URISyntaxException {
        LOG.debug("REST request to update ClaimNote : {}, {}", id, claimNote);
        if (claimNote.getId() == null) {
            throw new BadRequestAlertException("Invalid id", ENTITY_NAME, "idnull");
        }
        if (!Objects.equals(id, claimNote.getId())) {
            throw new BadRequestAlertException("Invalid ID", ENTITY_NAME, "idinvalid");
        }

        if (!claimNoteRepository.existsById(id)) {
            throw new BadRequestAlertException("Entity not found", ENTITY_NAME, "idnotfound");
        }

        claimNote = claimNoteService.update(claimNote);
        return ResponseEntity.ok()
            .headers(HeaderUtil.createEntityUpdateAlert(applicationName, false, ENTITY_NAME, claimNote.getId().toString()))
            .body(claimNote);
    }

    /**
     * {@code PATCH  /claim-notes/:id} : Partial updates given fields of an existing claimNote, field will ignore if it is null
     *
     * @param id the id of the claimNote to save.
     * @param claimNote the claimNote to update.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the updated claimNote,
     * or with status {@code 400 (Bad Request)} if the claimNote is not valid,
     * or with status {@code 404 (Not Found)} if the claimNote is not found,
     * or with status {@code 500 (Internal Server Error)} if the claimNote couldn't be updated.
     * @throws URISyntaxException if the Location URI syntax is incorrect.
     */
    @PatchMapping(value = "/{id}", consumes = { "application/json", "application/merge-patch+json" })
    public ResponseEntity<ClaimNote> partialUpdateClaimNote(
        @PathVariable(value = "id", required = false) final Long id,
        @NotNull @RequestBody ClaimNote claimNote
    ) throws URISyntaxException {
        LOG.debug("REST request to partially update ClaimNote : {}, {}", id, claimNote);
        if (claimNote.getId() == null) {
            throw new BadRequestAlertException("Invalid id", ENTITY_NAME, "idnull");
        }
        if (!Objects.equals(id, claimNote.getId())) {
            throw new BadRequestAlertException("Invalid ID", ENTITY_NAME, "idinvalid");
        }

        if (!claimNoteRepository.existsById(id)) {
            throw new BadRequestAlertException("Entity not found", ENTITY_NAME, "idnotfound");
        }

        Optional<ClaimNote> result = claimNoteService.partialUpdate(claimNote);

        return ResponseUtil.wrapOrNotFound(
            result,
            HeaderUtil.createEntityUpdateAlert(applicationName, false, ENTITY_NAME, claimNote.getId().toString())
        );
    }

    /**
     * {@code GET  /claim-notes} : get all the Claim Notes.
     *
     * @param eagerload flag to eager load entities from relationships (This is applicable for many-to-many).
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and the list of Claim Notes in body.
     */
    @GetMapping("")
    public List<ClaimNote> getAllClaimNotes(@RequestParam(name = "eagerload", required = false, defaultValue = "true") boolean eagerload) {
        LOG.debug("REST request to get all ClaimNotes");
        if (eagerload) {
            return claimNoteService.findAllWithEagerRelationships();
        } else {
            return claimNoteService.findAll();
        }
    }

    /**
     * {@code GET  /claim-notes/:id} : get the "id" claimNote.
     *
     * @param id the id of the claimNote to retrieve.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the claimNote, or with status {@code 404 (Not Found)}.
     */
    @GetMapping("/{id}")
    public ResponseEntity<ClaimNote> getClaimNote(@PathVariable("id") Long id) {
        LOG.debug("REST request to get ClaimNote : {}", id);
        Optional<ClaimNote> claimNote = claimNoteService.findOne(id);
        return ResponseUtil.wrapOrNotFound(claimNote);
    }

    /**
     * {@code DELETE  /claim-notes/:id} : delete the "id" claimNote.
     *
     * @param id the id of the claimNote to delete.
     * @return the {@link ResponseEntity} with status {@code 204 (NO_CONTENT)}.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteClaimNote(@PathVariable("id") Long id) {
        LOG.debug("REST request to delete ClaimNote : {}", id);
        claimNoteService.delete(id);
        return ResponseEntity.noContent()
            .headers(HeaderUtil.createEntityDeletionAlert(applicationName, false, ENTITY_NAME, id.toString()))
            .build();
    }
}
