package com.example.claimsdesk.quarkus;

import com.example.claimsdesk.core.ClaimsDeskCore;
import com.example.claimsdesk.core.claims.ClaimParticularsService.Particulars;
import com.example.claimsdesk.core.conversation.WaitingList.Waiting;
import com.example.claimsdesk.core.domain.Claim;
import com.example.claimsdesk.core.domain.ClaimNote;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.transaction.Transactional;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.ws.rs.DefaultValue;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.POST;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.PathParam;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;
import java.math.BigDecimal;
import java.util.List;
import org.jboss.resteasy.reactive.server.ServerExceptionMapper;

/**
 * The claims desk's claims: the list and page (each person sees only the claims they may), what is waiting, a claim's
 * particulars and timeline, and the approval a person records. The core's services decide; this translates HTTP.
 */
@Path("/api/claims")
public class ClaimResource {

    public record Approval(@NotNull BigDecimal amount) {}

    private final ClaimsDeskCore core;
    private final SecurityIdentity identity;

    ClaimResource(ClaimsDeskCore core, SecurityIdentity identity) {
        this.core = core;
        this.identity = identity;
    }

    @GET
    @Transactional
    public List<Claim> all(@QueryParam("eagerload") @DefaultValue("true") boolean eagerload) {
        return core.claimService().findAll(eagerload, Actors.of(identity));
    }

    @GET
    @Path("/{id}")
    @Transactional
    public Response one(@PathParam("id") Long id, UriInfo uri) {
        return core
            .claimService()
            .findOne(id, Actors.of(identity))
            .map(claim -> Response.ok(claim).build())
            .orElseGet(() -> Problems.problem(404, "Not Found", "404 NOT_FOUND", Problems.TYPE, "error.http.404", uri, java.util.Map.of()));
    }

    @GET
    @Path("/waiting")
    @Transactional
    public List<Waiting> waiting() {
        return core.waitingList().waiting(Actors.of(identity));
    }

    /** The policyholder, the amounts and the payable maximum, the evidence, and the people on the claim. Read only. */
    @GET
    @Path("/{claimId}/particulars")
    @Transactional
    public Particulars particulars(@PathParam("claimId") Long claimId) {
        return core.claimParticularsService().particulars(claimId, Actors.of(identity));
    }

    @GET
    @Path("/{claimId}/timeline")
    @Transactional
    public List<ClaimNote> timeline(@PathParam("claimId") Long claimId) {
        return core.claimDecisionService().timeline(claimId, Actors.of(identity));
    }

    @POST
    @Path("/{claimId}/approval")
    @Transactional
    public Claim approve(@PathParam("claimId") Long claimId, @Valid @NotNull Approval approval) {
        return core.claimDecisionService().approve(claimId, approval.amount(), Actors.of(identity));
    }

    /** The core refuses the amount or the claim's state: 400, its reason as text. */
    @ServerExceptionMapper
    Response cannotApprove(IllegalArgumentException e) {
        return Response.status(400).type("text/plain;charset=UTF-8").entity(e.getMessage()).build();
    }
}
