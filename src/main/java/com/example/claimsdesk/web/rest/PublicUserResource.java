package com.example.claimsdesk.web.rest;

import com.example.claimsdesk.core.Page;
import com.example.claimsdesk.core.users.UserManagement;
import com.example.claimsdesk.core.users.dto.UserDTO;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code GET /api/users}: the activated users, for the entity screens' pickers; anyone signed in. */
@RestController
@RequestMapping("/api")
public class PublicUserResource {

    private static final Logger LOG = LoggerFactory.getLogger(PublicUserResource.class);

    private final UserManagement users;

    public PublicUserResource(UserManagement users) {
        this.users = users;
    }

    @GetMapping("/users")
    public ResponseEntity<List<UserDTO>> getAllPublicUsers(@org.springdoc.core.annotations.ParameterObject Pageable pageable) {
        LOG.debug("REST request to get all public User names");
        var request = Pages.request(pageable);
        if (!request.sortsOnlyBy(UserManagement.PUBLIC_SORT)) {
            return ResponseEntity.badRequest().build();
        }
        Page<UserDTO> page = users.publicUsers(request);
        return new ResponseEntity<>(page.content(), Pages.headers(page, pageable), HttpStatus.OK);
    }
}
