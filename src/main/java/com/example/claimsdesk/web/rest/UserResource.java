package com.example.claimsdesk.web.rest;

import com.example.claimsdesk.core.AuthoritiesConstants;
import com.example.claimsdesk.core.Constants;
import com.example.claimsdesk.core.Page;
import com.example.claimsdesk.core.domain.User;
import com.example.claimsdesk.core.users.UserManagement;
import com.example.claimsdesk.core.users.dto.AdminUserDTO;
import com.example.claimsdesk.security.Actors;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Pattern;
import java.net.URI;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tech.jhipster.web.util.HeaderUtil;
import tech.jhipster.web.util.ResponseUtil;

/**
 * The administrator's user management, {@code /api/admin/users}: {@code ROLE_ADMIN} only. The core's
 * {@link UserManagement} decides; this translates HTTP, paging included ({@link Pages}).
 */
@RestController
@RequestMapping("/api/admin")
public class UserResource {

    private static final Logger LOG = LoggerFactory.getLogger(UserResource.class);

    @Value("${jhipster.clientApp.name:claimsdesk}")
    private String applicationName;

    private final UserManagement users;

    public UserResource(UserManagement users) {
        this.users = users;
    }

    @PostMapping("/users")
    @PreAuthorize("hasAuthority(\"" + AuthoritiesConstants.ADMIN + "\")")
    public ResponseEntity<User> createUser(@Valid @RequestBody AdminUserDTO userDTO, Authentication authentication) {
        LOG.debug("REST request to save User : {}", userDTO);
        User newUser = users.create(userDTO, Actors.of(authentication));
        return ResponseEntity.created(URI.create("/api/admin/users/" + newUser.getLogin()))
            .headers(HeaderUtil.createAlert(applicationName, "A user is created with identifier " + newUser.getLogin(), newUser.getLogin()))
            .body(newUser);
    }

    @PutMapping({ "/users", "/users/{login}" })
    @PreAuthorize("hasAuthority(\"" + AuthoritiesConstants.ADMIN + "\")")
    public ResponseEntity<AdminUserDTO> updateUser(
        @PathVariable(name = "login", required = false) @Pattern(regexp = Constants.LOGIN_REGEX) String login,
        @Valid @RequestBody AdminUserDTO userDTO,
        Authentication authentication
    ) {
        LOG.debug("REST request to update User : {}", userDTO);
        return ResponseUtil.wrapOrNotFound(
            users.update(userDTO, Actors.of(authentication)),
            HeaderUtil.createAlert(applicationName, "A user is updated with identifier " + userDTO.getLogin(), userDTO.getLogin())
        );
    }

    @GetMapping("/users")
    @PreAuthorize("hasAuthority(\"" + AuthoritiesConstants.ADMIN + "\")")
    public ResponseEntity<List<AdminUserDTO>> getAllUsers(
        @org.springdoc.core.annotations.ParameterObject Pageable pageable,
        Authentication authentication
    ) {
        LOG.debug("REST request to get all User for an admin");
        var request = Pages.request(pageable);
        if (!request.sortsOnlyBy(UserManagement.MANAGED_SORT)) {
            return ResponseEntity.badRequest().build();
        }
        Page<AdminUserDTO> page = users.all(request, Actors.of(authentication));
        return new ResponseEntity<>(page.content(), Pages.headers(page, pageable), HttpStatus.OK);
    }

    @GetMapping("/users/{login}")
    @PreAuthorize("hasAuthority(\"" + AuthoritiesConstants.ADMIN + "\")")
    public ResponseEntity<AdminUserDTO> getUser(
        @PathVariable("login") @Pattern(regexp = Constants.LOGIN_REGEX) String login,
        Authentication authentication
    ) {
        LOG.debug("REST request to get User : {}", login);
        return ResponseUtil.wrapOrNotFound(users.one(login, Actors.of(authentication)));
    }

    @DeleteMapping("/users/{login}")
    @PreAuthorize("hasAuthority(\"" + AuthoritiesConstants.ADMIN + "\")")
    public ResponseEntity<Void> deleteUser(
        @PathVariable("login") @Pattern(regexp = Constants.LOGIN_REGEX) String login,
        Authentication authentication
    ) {
        LOG.debug("REST request to delete User: {}", login);
        users.delete(login, Actors.of(authentication));
        return ResponseEntity.noContent()
            .headers(HeaderUtil.createAlert(applicationName, "A user is deleted with identifier " + login, login))
            .build();
    }
}
