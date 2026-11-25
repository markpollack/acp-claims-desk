package com.example.claimsdesk.web.rest;

import com.example.claimsdesk.core.claims.ClaimService;
import com.example.claimsdesk.core.domain.Claim;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code /api/claims}: the claim list and page, and the claim entity screens. Adjusters and supervisors read, each only
 * the claims they may see; only supervisors write, and never a decision. The core's {@link ClaimService} decides.
 */
@RestController
@RequestMapping("/api/claims")
public class ClaimResource extends EntityResource<Claim> {

    public ClaimResource(ClaimService service) {
        super(service, "/api/claims", Claim::getId);
    }
}
