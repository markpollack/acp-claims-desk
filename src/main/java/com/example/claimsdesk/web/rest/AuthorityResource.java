package com.example.claimsdesk.web.rest;

import com.example.claimsdesk.core.domain.Authority;
import com.example.claimsdesk.core.users.AuthorityService;
import com.example.claimsdesk.security.Actors;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tech.jhipster.web.util.HeaderUtil;
import tech.jhipster.web.util.ResponseUtil;

/** {@code /api/authorities}: the roles, for the user management screens; {@code ROLE_ADMIN} only. */
@RestController
@RequestMapping("/api/authorities")
public class AuthorityResource {

    private static final Logger LOG = LoggerFactory.getLogger(AuthorityResource.class);

    @Value("${jhipster.clientApp.name:claimsdesk}")
    private String applicationName;

    private final AuthorityService authorities;

    public AuthorityResource(AuthorityService authorities) {
        this.authorities = authorities;
    }

    @PostMapping("")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN')")
    public ResponseEntity<Authority> createAuthority(@Valid @RequestBody Authority authority, Authentication authentication) {
        LOG.debug("REST request to save Authority : {}", authority);
        Authority created = authorities.create(authority, Actors.of(authentication));
        return ResponseEntity.created(URI.create("/api/authorities/" + created.getName()))
            .headers(HeaderUtil.createEntityCreationAlert(applicationName, false, AuthorityService.ENTITY_NAME, created.getName()))
            .body(created);
    }

    @GetMapping("")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN')")
    public List<Authority> getAllAuthorities(Authentication authentication) {
        LOG.debug("REST request to get all Authorities");
        return authorities.all(Actors.of(authentication));
    }

    @GetMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN')")
    public ResponseEntity<Authority> getAuthority(@PathVariable("id") String id, Authentication authentication) {
        LOG.debug("REST request to get Authority : {}", id);
        return ResponseUtil.wrapOrNotFound(authorities.one(id, Actors.of(authentication)));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN')")
    public ResponseEntity<Void> deleteAuthority(@PathVariable("id") String id, Authentication authentication) {
        LOG.debug("REST request to delete Authority : {}", id);
        authorities.delete(id, Actors.of(authentication));
        return ResponseEntity.noContent()
            .headers(HeaderUtil.createEntityDeletionAlert(applicationName, false, AuthorityService.ENTITY_NAME, id))
            .build();
    }
}
