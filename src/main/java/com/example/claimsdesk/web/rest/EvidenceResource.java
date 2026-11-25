package com.example.claimsdesk.web.rest;

import com.example.claimsdesk.core.domain.Evidence;
import com.example.claimsdesk.core.entities.EvidenceService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code /api/evidences}: the evidence entity screens. The core's {@link EvidenceService} decides. */
@RestController
@RequestMapping("/api/evidences")
public class EvidenceResource extends EntityResource<Evidence> {

    public EvidenceResource(EvidenceService service) {
        super(service, "/api/evidences", Evidence::getId);
    }
}
