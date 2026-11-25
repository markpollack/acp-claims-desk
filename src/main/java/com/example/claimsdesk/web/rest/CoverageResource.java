package com.example.claimsdesk.web.rest;

import com.example.claimsdesk.core.domain.Coverage;
import com.example.claimsdesk.core.entities.CoverageService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code /api/coverages}: the coverage entity screens. The core's {@link CoverageService} decides. */
@RestController
@RequestMapping("/api/coverages")
public class CoverageResource extends EntityResource<Coverage> {

    public CoverageResource(CoverageService service) {
        super(service, "/api/coverages", Coverage::getId);
    }
}
