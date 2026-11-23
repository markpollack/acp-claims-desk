package com.example.claimsdesk.web.rest;

import com.example.claimsdesk.domain.Policy;
import com.example.claimsdesk.repository.PolicyRepository;
import com.example.claimsdesk.service.PolicyService;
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
 * REST controller for managing {@link com.example.claimsdesk.domain.Policy}.
 */
@RestController
@RequestMapping("/api/policies")
public class PolicyResource {

    private static final Logger LOG = LoggerFactory.getLogger(PolicyResource.class);

    private static final String ENTITY_NAME = "policy";

    @Value("${jhipster.clientApp.name:claimsdesk}")
    private String applicationName;

    private final PolicyService policyService;

    private final PolicyRepository policyRepository;

    public PolicyResource(PolicyService policyService, PolicyRepository policyRepository) {
        this.policyService = policyService;
        this.policyRepository = policyRepository;
    }

    /**
     * {@code POST  /policies} : Create a new policy.
     *
     * @param policy the policy to create.
     * @return the {@link ResponseEntity} with status {@code 201 (Created)} and with body the new policy, or with status {@code 400 (Bad Request)} if the policy already has an ID.
     * @throws URISyntaxException if the Location URI syntax is incorrect.
     */
    @PostMapping("")
    public ResponseEntity<Policy> createPolicy(@Valid @RequestBody Policy policy) throws URISyntaxException {
        LOG.debug("REST request to save Policy : {}", policy);
        if (policy.getId() != null) {
            throw new BadRequestAlertException("A new policy cannot already have an ID", ENTITY_NAME, "idexists");
        }
        policy = policyService.save(policy);
        return ResponseEntity.created(new URI("/api/policies/" + policy.getId()))
            .headers(HeaderUtil.createEntityCreationAlert(applicationName, false, ENTITY_NAME, policy.getId().toString()))
            .body(policy);
    }

    /**
     * {@code PUT  /policies/:id} : Updates an existing policy.
     *
     * @param id the id of the policy to save.
     * @param policy the policy to update.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the updated policy,
     * or with status {@code 400 (Bad Request)} if the policy is not valid,
     * or with status {@code 500 (Internal Server Error)} if the policy couldn't be updated.
     * @throws URISyntaxException if the Location URI syntax is incorrect.
     */
    @PutMapping("/{id}")
    public ResponseEntity<Policy> updatePolicy(
        @PathVariable(value = "id", required = false) final Long id,
        @Valid @RequestBody Policy policy
    ) throws URISyntaxException {
        LOG.debug("REST request to update Policy : {}, {}", id, policy);
        if (policy.getId() == null) {
            throw new BadRequestAlertException("Invalid id", ENTITY_NAME, "idnull");
        }
        if (!Objects.equals(id, policy.getId())) {
            throw new BadRequestAlertException("Invalid ID", ENTITY_NAME, "idinvalid");
        }

        if (!policyRepository.existsById(id)) {
            throw new BadRequestAlertException("Entity not found", ENTITY_NAME, "idnotfound");
        }

        policy = policyService.update(policy);
        return ResponseEntity.ok()
            .headers(HeaderUtil.createEntityUpdateAlert(applicationName, false, ENTITY_NAME, policy.getId().toString()))
            .body(policy);
    }

    /**
     * {@code PATCH  /policies/:id} : Partial updates given fields of an existing policy, field will ignore if it is null
     *
     * @param id the id of the policy to save.
     * @param policy the policy to update.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the updated policy,
     * or with status {@code 400 (Bad Request)} if the policy is not valid,
     * or with status {@code 404 (Not Found)} if the policy is not found,
     * or with status {@code 500 (Internal Server Error)} if the policy couldn't be updated.
     * @throws URISyntaxException if the Location URI syntax is incorrect.
     */
    @PatchMapping(value = "/{id}", consumes = { "application/json", "application/merge-patch+json" })
    public ResponseEntity<Policy> partialUpdatePolicy(
        @PathVariable(value = "id", required = false) final Long id,
        @NotNull @RequestBody Policy policy
    ) throws URISyntaxException {
        LOG.debug("REST request to partially update Policy : {}, {}", id, policy);
        if (policy.getId() == null) {
            throw new BadRequestAlertException("Invalid id", ENTITY_NAME, "idnull");
        }
        if (!Objects.equals(id, policy.getId())) {
            throw new BadRequestAlertException("Invalid ID", ENTITY_NAME, "idinvalid");
        }

        if (!policyRepository.existsById(id)) {
            throw new BadRequestAlertException("Entity not found", ENTITY_NAME, "idnotfound");
        }

        Optional<Policy> result = policyService.partialUpdate(policy);

        return ResponseUtil.wrapOrNotFound(
            result,
            HeaderUtil.createEntityUpdateAlert(applicationName, false, ENTITY_NAME, policy.getId().toString())
        );
    }

    /**
     * {@code GET  /policies} : get all the Policies.
     *
     * @param eagerload flag to eager load entities from relationships (This is applicable for many-to-many).
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and the list of Policies in body.
     */
    @GetMapping("")
    public List<Policy> getAllPolicies(@RequestParam(name = "eagerload", required = false, defaultValue = "true") boolean eagerload) {
        LOG.debug("REST request to get all Policies");
        if (eagerload) {
            return policyService.findAllWithEagerRelationships();
        } else {
            return policyService.findAll();
        }
    }

    /**
     * {@code GET  /policies/:id} : get the "id" policy.
     *
     * @param id the id of the policy to retrieve.
     * @return the {@link ResponseEntity} with status {@code 200 (OK)} and with body the policy, or with status {@code 404 (Not Found)}.
     */
    @GetMapping("/{id}")
    public ResponseEntity<Policy> getPolicy(@PathVariable("id") Long id) {
        LOG.debug("REST request to get Policy : {}", id);
        Optional<Policy> policy = policyService.findOne(id);
        return ResponseUtil.wrapOrNotFound(policy);
    }

    /**
     * {@code DELETE  /policies/:id} : delete the "id" policy.
     *
     * @param id the id of the policy to delete.
     * @return the {@link ResponseEntity} with status {@code 204 (NO_CONTENT)}.
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deletePolicy(@PathVariable("id") Long id) {
        LOG.debug("REST request to delete Policy : {}", id);
        policyService.delete(id);
        return ResponseEntity.noContent()
            .headers(HeaderUtil.createEntityDeletionAlert(applicationName, false, ENTITY_NAME, id.toString()))
            .build();
    }
}
