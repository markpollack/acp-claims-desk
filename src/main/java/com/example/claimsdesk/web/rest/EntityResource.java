package com.example.claimsdesk.web.rest;

import com.example.claimsdesk.core.entities.EntityService;
import com.example.claimsdesk.security.Actors;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.util.List;
import java.util.function.Function;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import tech.jhipster.web.util.HeaderUtil;
import tech.jhipster.web.util.ResponseUtil;

/**
 * An entity screen's REST endpoints, {@code /api/<entities>}, on Spring MVC: each translates the request into a call on
 * the core's {@link EntityService}, which checks it and who may make it, and the answer back into JSON with JHipster's
 * alert headers. Nothing else.
 */
abstract class EntityResource<T> {

    @Value("${jhipster.clientApp.name:claimsdesk}")
    private String applicationName;

    private final EntityService<T> service;
    private final String path;
    private final Function<T, Long> id;

    EntityResource(EntityService<T> service, String path, Function<T, Long> id) {
        this.service = service;
        this.path = path;
        this.id = id;
    }

    @PostMapping("")
    public ResponseEntity<T> create(@Valid @RequestBody T entity, Authentication authentication) {
        T created = service.create(entity, Actors.of(authentication));
        String createdId = id.apply(created).toString();
        return ResponseEntity.created(URI.create(path + "/" + createdId))
            .headers(HeaderUtil.createEntityCreationAlert(applicationName, false, service.entityName(), createdId))
            .body(created);
    }

    @PutMapping("/{id}")
    public ResponseEntity<T> update(
        @PathVariable(value = "id", required = false) final Long pathId,
        @Valid @RequestBody T entity,
        Authentication authentication
    ) {
        T updated = service.update(pathId, entity, Actors.of(authentication));
        return ResponseEntity.ok()
            .headers(HeaderUtil.createEntityUpdateAlert(applicationName, false, service.entityName(), id.apply(updated).toString()))
            .body(updated);
    }

    @PatchMapping(value = "/{id}", consumes = { "application/json", "application/merge-patch+json" })
    public ResponseEntity<T> partialUpdate(
        @PathVariable(value = "id", required = false) final Long pathId,
        @NotNull @RequestBody T patch,
        Authentication authentication
    ) {
        return ResponseUtil.wrapOrNotFound(
            service.partialUpdate(pathId, patch, Actors.of(authentication)),
            HeaderUtil.createEntityUpdateAlert(applicationName, false, service.entityName(), String.valueOf(id.apply(patch)))
        );
    }

    @GetMapping("")
    public List<T> getAll(
        @RequestParam(name = "eagerload", required = false, defaultValue = "true") boolean eagerload,
        Authentication authentication
    ) {
        return service.findAll(eagerload, Actors.of(authentication));
    }

    @GetMapping("/{id}")
    public ResponseEntity<T> get(@PathVariable("id") Long id, Authentication authentication) {
        return ResponseUtil.wrapOrNotFound(service.findOne(id, Actors.of(authentication)));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable("id") Long id, Authentication authentication) {
        service.delete(id, Actors.of(authentication));
        return ResponseEntity.noContent()
            .headers(HeaderUtil.createEntityDeletionAlert(applicationName, false, service.entityName(), id.toString()))
            .build();
    }
}
