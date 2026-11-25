package com.example.claimsdesk.quarkus;

import com.example.claimsdesk.core.ClaimsDeskCore;
import com.example.claimsdesk.core.users.Account;
import io.quarkus.security.identity.SecurityIdentity;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;

/** {@code GET /api/account}: the person signed in. The core's {@code UserService} answers. */
@Path("/api/account")
public class AccountResource {

    private final ClaimsDeskCore core;
    private final SecurityIdentity identity;

    AccountResource(ClaimsDeskCore core, SecurityIdentity identity) {
        this.core = core;
        this.identity = identity;
    }

    @GET
    @Transactional
    public Account account() {
        return core.userService().account(identity.getPrincipal().getName());
    }
}
