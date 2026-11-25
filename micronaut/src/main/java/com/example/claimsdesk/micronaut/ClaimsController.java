package com.example.claimsdesk.micronaut;

import com.example.claimsdesk.core.claims.ClaimDecisionService;
import com.example.claimsdesk.core.claims.ClaimParticularsService;
import com.example.claimsdesk.core.claims.ClaimParticularsService.Particulars;
import com.example.claimsdesk.core.claims.ClaimService;
import com.example.claimsdesk.core.conversation.WaitingList;
import com.example.claimsdesk.core.conversation.WaitingList.Waiting;
import com.example.claimsdesk.core.domain.Claim;
import com.example.claimsdesk.core.domain.ClaimNote;
import io.micronaut.core.annotation.Introspected;
import io.micronaut.http.HttpResponse;
import io.micronaut.http.MediaType;
import io.micronaut.http.annotation.Body;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Error;
import io.micronaut.http.annotation.Get;
import io.micronaut.http.annotation.Post;
import io.micronaut.http.annotation.QueryValue;
import io.micronaut.scheduling.TaskExecutors;
import io.micronaut.scheduling.annotation.ExecuteOn;
import io.micronaut.security.authentication.Authentication;
import io.micronaut.transaction.annotation.Transactional;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.List;

/**
 * {@code /api/claims}: the claims the person may see, one claim, its particulars and timeline, what is waiting for the
 * person, and the approval a person records (the agent's draft is not one). The core's services decide; this
 * translates.
 */
@Controller("/api/claims")
@ExecuteOn(TaskExecutors.BLOCKING)
class ClaimsController {

    @Introspected
    record Approval(@NotNull BigDecimal amount) {}

    private final ClaimService claims;
    private final ClaimDecisionService decisions;
    private final ClaimParticularsService particulars;
    private final WaitingList waitingList;

    ClaimsController(ClaimService claims, ClaimDecisionService decisions, ClaimParticularsService particulars, WaitingList waitingList) {
        this.claims = claims;
        this.decisions = decisions;
        this.particulars = particulars;
        this.waitingList = waitingList;
    }

    @Get
    @Transactional(readOnly = true)
    List<Claim> all(@QueryValue(defaultValue = "true") boolean eagerload, Authentication authentication) {
        return claims.findAll(eagerload, Actors.of(authentication));
    }

    @Get("/waiting")
    @Transactional(readOnly = true)
    List<Waiting> waiting(Authentication authentication) {
        return waitingList.waiting(Actors.of(authentication));
    }

    @Get("/{id}")
    @Transactional(readOnly = true)
    Claim one(Long id, Authentication authentication) {
        return claims.findOne(id, Actors.of(authentication)).orElseThrow(Problems.Missing::new);
    }

    /** The policyholder, the amounts and the payable maximum, the evidence, and the people on the claim. */
    @Get("/{claimId}/particulars")
    @Transactional(readOnly = true)
    Particulars particulars(Long claimId, Authentication authentication) {
        return particulars.particulars(claimId, Actors.of(authentication));
    }

    @Get("/{claimId}/timeline")
    @Transactional(readOnly = true)
    List<ClaimNote> timeline(Long claimId, Authentication authentication) {
        return decisions.timeline(claimId, Actors.of(authentication));
    }

    @Post("/{claimId}/approval")
    @Transactional
    Claim approve(Long claimId, @Valid @Body Approval approval, Authentication authentication) {
        return decisions.approve(claimId, approval.amount(), Actors.of(authentication));
    }

    /** The approval's refusal of the amount or the claim's state: 400 with its reason as text. */
    @Error(exception = IllegalArgumentException.class)
    HttpResponse<String> cannotApprove(IllegalArgumentException e) {
        return HttpResponse.badRequest(e.getMessage()).contentType(MediaType.TEXT_PLAIN + ";charset=UTF-8");
    }
}
