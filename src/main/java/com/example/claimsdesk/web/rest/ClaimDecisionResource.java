package com.example.claimsdesk.web.rest;

import com.example.claimsdesk.core.claims.ClaimDecisionService;
import com.example.claimsdesk.core.claims.ClaimParticularsService;
import com.example.claimsdesk.core.claims.ClaimParticularsService.Particulars;
import com.example.claimsdesk.core.domain.Claim;
import com.example.claimsdesk.core.domain.ClaimNote;
import com.example.claimsdesk.security.Actors;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * A claim's timeline, the approval a person records (the agent's draft is not one), and the claim's particulars as the
 * claim page shows them, with the payable maximum the code computes. The core's services decide; this translates.
 */
@RestController
@RequestMapping("/api/claims/{claimId}")
public class ClaimDecisionResource {

    public record Approval(@NotNull BigDecimal amount) {}

    private final ClaimDecisionService decisions;
    private final ClaimParticularsService particulars;

    public ClaimDecisionResource(ClaimDecisionService decisions, ClaimParticularsService particulars) {
        this.decisions = decisions;
        this.particulars = particulars;
    }

    @PostMapping("/approval")
    public Claim approve(@PathVariable Long claimId, @Valid @RequestBody Approval approval, Authentication authentication) {
        return decisions.approve(claimId, approval.amount(), Actors.of(authentication));
    }

    @GetMapping("/timeline")
    public List<ClaimNote> timeline(@PathVariable Long claimId, Authentication authentication) {
        return decisions.timeline(claimId, Actors.of(authentication));
    }

    /** The policyholder, the amounts and the payable maximum, the evidence, and the people on the claim. Read only. */
    @GetMapping("/particulars")
    public Particulars particulars(@PathVariable Long claimId, Authentication authentication) {
        return particulars.particulars(claimId, Actors.of(authentication));
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<String> cannotApprove(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(e.getMessage());
    }
}
