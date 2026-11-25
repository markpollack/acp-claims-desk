package com.example.claimsdesk.web.rest;

import com.example.claimsdesk.core.domain.PolicyHolder;
import com.example.claimsdesk.core.entities.PolicyHolderService;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code /api/policy-holders}: the policy holder entity screens. The core's {@link PolicyHolderService} decides. */
@RestController
@RequestMapping("/api/policy-holders")
public class PolicyHolderResource extends EntityResource<PolicyHolder> {

    public PolicyHolderResource(PolicyHolderService service) {
        super(service, "/api/policy-holders", PolicyHolder::getId);
    }
}
