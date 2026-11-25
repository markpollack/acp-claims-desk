package com.example.claimsdesk.web.rest;

import com.example.claimsdesk.core.ClaimsDeskCore;
import com.example.claimsdesk.core.claims.ClaimParticularsService.Particulars;
import com.example.claimsdesk.core.conversation.WaitingList.Waiting;
import com.example.claimsdesk.core.domain.Claim;
import com.example.claimsdesk.core.domain.ClaimNote;
import com.example.claimsdesk.security.Actors;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * {@code /api/claims}: the claims the person may see, one claim, its particulars and timeline, what is waiting for the
 * person, and the approval a person records (the agent's draft is not one). The core's services decide; this
 * translates.
 */
@RestController
@RequestMapping("/api/claims")
public class ClaimResource {

    public record Approval(@NotNull BigDecimal amount) {}

    private final ClaimsDeskCore core;

    public ClaimResource(ClaimsDeskCore core) {
        this.core = core;
    }

    @GetMapping
    @Transactional(readOnly = true)
    public List<Claim> all(Authentication authentication) {
        return core.claimService().claims(Actors.of(authentication));
    }

    @GetMapping("/waiting")
    public List<Waiting> waiting(Authentication authentication) {
        return core.waitingList().waiting(Actors.of(authentication));
    }

    @GetMapping("/{id}")
    @Transactional(readOnly = true)
    public Claim one(@PathVariable Long id, Authentication authentication) {
        return core.claimService().claim(id, Actors.of(authentication));
    }

    /** The policyholder, the amounts and the payable maximum, the evidence, and the people on the claim. */
    @GetMapping("/{claimId}/particulars")
    @Transactional(readOnly = true)
    public Particulars particulars(@PathVariable Long claimId, Authentication authentication) {
        return core.claimParticularsService().particulars(claimId, Actors.of(authentication));
    }

    @GetMapping("/{claimId}/timeline")
    @Transactional(readOnly = true)
    public List<ClaimNote> timeline(@PathVariable Long claimId, Authentication authentication) {
        return core.claimDecisionService().timeline(claimId, Actors.of(authentication));
    }

    @PostMapping("/{claimId}/approval")
    @Transactional
    public Claim approve(@PathVariable Long claimId, @Valid @RequestBody Approval approval, Authentication authentication) {
        return core.claimDecisionService().approve(claimId, approval.amount(), Actors.of(authentication)).claim();
    }

    /** The approval's refusal of the amount or the claim's state: 400 with its reason as text. */
    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<String> cannotApprove(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(e.getMessage());
    }
}
