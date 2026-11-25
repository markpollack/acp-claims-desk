package com.example.claimsdesk.web.rest;

import com.example.claimsdesk.core.domain.ClaimNote;
import com.example.claimsdesk.core.entities.ClaimNoteService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code /api/claim-notes}: the claim note entity screens. The core's {@link ClaimNoteService} decides. */
@RestController
@RequestMapping("/api/claim-notes")
public class ClaimNoteResource extends EntityResource<ClaimNote> {

    public ClaimNoteResource(ClaimNoteService service) {
        super(service, "/api/claim-notes", ClaimNote::getId);
    }
}
