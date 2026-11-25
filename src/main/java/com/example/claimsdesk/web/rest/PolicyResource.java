package com.example.claimsdesk.web.rest;

import com.example.claimsdesk.core.domain.Policy;
import com.example.claimsdesk.core.entities.PolicyService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code /api/policies}: the policy entity screens. The core's {@link PolicyService} decides. */
@RestController
@RequestMapping("/api/policies")
public class PolicyResource extends EntityResource<Policy> {

    public PolicyResource(PolicyService service) {
        super(service, "/api/policies", Policy::getId);
    }
}
