package com.example.claimsdesk.web.rest;

import com.example.claimsdesk.domain.PolicyHolder;
import com.example.claimsdesk.repository.PolicyHolderRepository;
import com.example.claimsdesk.service.PolicyHolderService;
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
 * REST controller for managing {@link com.example.claimsdesk.domain.PolicyHolder}.
 */
@RestController
@RequestMapping("/api/policy-holders")
public class PolicyHolderResource {

    private static final Logger LOG = LoggerFactory.getLogger(PolicyHolderResource.class);

    private static final String ENTITY_NAME = "policyHolder";

    @Value("${jhipster.clientApp.name:claimsdesk}")
    private String applicationName;

    private final PolicyHolderService policyHolderService;

    private final PolicyHolderRepository policyHolderRepository;

    public PolicyHolderResource(PolicyHolderService policyHolderService, PolicyHolderRepository policyHolderRepository) {
        this.policyHolderService = policyHolderService;
        this.policyHolderRepository = policyHolderRepository;
    }

    /**
     * {@code POST  /policy-holders} : Create a new policyHolder.
     *
     * @param policyHolder the policyHolder to create.
     * @return the {@link ResponseEntity} with status {@code 201 (Created)} and with body the new policyHolder, or with status {@code 400 (Bad Request)} if the policyHolder already has an ID.
     * @throws URISyntaxException if the Location URI syntax is incorrect.
     */
    @PostMapping("")
    public ResponseEntity<PolicyHolder> createPolicyHolder(@Valid @RequestBody PolicyHolder policyHolder) throws URISyntaxException {
        LOG.debug("REST request to save PolicyHolder : {}", policyHolder);
        if (policyHolder.getId() != null) {
            throw new BadRequestAlertException("A new policyHolder cannot already have an ID", ENTITY_NAME, "idexists");
        }
        policyHolder = policyHolderService.save(policyHolder);
        return ResponseEntity.created(new URI("/api/policy-holders/" + policyHolder.getId()))
            .headers(HeaderUtil.createEntityCreationAlert(applicationName, false, ENTITY_NAME, policyHolder.getId().toString()))
            .body(policyHolder);
    }

    /**
     * {@code PUT  /policy-holders/:id} : Updates an existing policyHolder.
     *
     * @param id the id of the policyHolder to save.
     * @param policyHolder the policyHolder to update.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the updated policyHolder,
     * or with status {@code 400 (Bad Request)} if the policyHolder is not valid,
     * or with status {@code 500 (Internal Server Error)} if the policyHolder couldn't be updated.
     * @throws URISyntaxException if the Location URI syntax is incorrect.
     */
    @PutMapping("/{id}")
    public ResponseEntity<PolicyHolder> updatePolicyHolder(
        @PathVariable(value = "id", required = false) final Long id,
        @Valid @RequestBody PolicyHolder policyHolder
    ) throws URISyntaxException {
        LOG.debug("REST request to update PolicyHolder : {}, {}", id, policyHolder);
        if (policyHolder.getId() == null) {
            throw new BadRequestAlertException("Invalid id", ENTITY_NAME, "idnull");
        }
        if (!Objects.equals(id, policyHolder.getId())) {
            throw new BadRequestAlertException("Invalid ID", ENTITY_NAME, "idinvalid");
        }

        if (!policyHolderRepository.existsById(id)) {
            throw new BadRequestAlertException("Entity not found", ENTITY_NAME, "idnotfound");
        }

        policyHolder = policyHolderService.update(policyHolder);
        return ResponseEntity.ok()
            .headers(HeaderUtil.createEntityUpdateAlert(applicationName, false, ENTITY_NAME, policyHolder.getId().toString()))
            .body(policyHolder);
    }

    /**
     * {@code PATCH  /policy-holders/:id} : Partial updates given fields of an existing policyHolder, field will ignore if it is null
     *
     * @param id the id of the policyHolder to save.
     * @param policyHolder the policyHolder to update.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the updated policyHolder,
     * or with status {@code 400 (Bad Request)} if the policyHolder is not valid,
     * or with status {@code 404 (Not Found)} if the policyHolder is not found,
     * or with status {@code 500 (Internal Server Error)} if the policyHolder couldn't be updated.
     * @throws URISyntaxException if the Location URI syntax is incorrect.
     */
    @PatchMapping(value = "/{id}", consumes = { "application/json", "application/merge-patch+json" })
    public ResponseEntity<PolicyHolder> partialUpdatePolicyHolder(
        @PathVariable(value = "id", required = false) final Long id,
        @NotNull @RequestBody PolicyHolder policyHolder
    ) throws URISyntaxException {
        LOG.debug("REST request to partially update PolicyHolder : {}, {}", id, policyHolder);
        if (policyHolder.getId() == null) {
            throw new BadRequestAlertException("Invalid id", ENTITY_NAME, "idnull");
        }
        if (!Objects.equals(id, policyHolder.getId())) {
            throw new BadRequestAlertException("Invalid ID", ENTITY_NAME, "idinvalid");
        }

        if (!policyHolderRepository.existsById(id)) {
            throw new BadRequestAlertException("Entity not found", ENTITY_NAME, "idnotfound");
        }

        Optional<PolicyHolder> result = policyHolderService.partialUpdate(policyHolder);

        return ResponseUtil.wrapOrNotFound(
            result,
            HeaderUtil.createEntityUpdateAlert(applicationName, false, ENTITY_NAME, policyHolder.getId().toString())
        );
    }

    /**
     * {@code GET  /policy-holders} : get all the Policy Holders.
     *
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and the list of Policy Holders in body.
     */
    @GetMapping("")
    public List<PolicyHolder> getAllPolicyHolders() {
        LOG.debug("REST request to get all PolicyHolders");
        return policyHolderService.findAll();
    }

    /**
     * {@code GET  /policy-holders/:id} : get the "id" policyHolder.
     *
     * @param id the id of the policyHolder to retrieve.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the policyHolder, or with status {@code 404 (Not Found)}.
     */
    @GetMapping("/{id}")
    public ResponseEntity<PolicyHolder> getPolicyHolder(@PathVariable("id") Long id) {
        LOG.debug("REST request to get PolicyHolder : {}", id);
        Optional<PolicyHolder> policyHolder = policyHolderService.findOne(id);
        return ResponseUtil.wrapOrNotFound(policyHolder);
    }

    /**
     * {@code DELETE  /policy-holders/:id} : delete the "id" policyHolder.
     *
     * @param id the id of the policyHolder to delete.
     * @return the {@link ResponseEntity} with status {@code 204 (NO_CONTENT)}.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletePolicyHolder(@PathVariable("id") Long id) {
        LOG.debug("REST request to delete PolicyHolder : {}", id);
        policyHolderService.delete(id);
        return ResponseEntity.noContent()
            .headers(HeaderUtil.createEntityDeletionAlert(applicationName, false, ENTITY_NAME, id.toString()))
            .build();
    }
}
