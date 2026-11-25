package com.example.claimsdesk.micronaut;

import com.example.claimsdesk.core.ClaimsDeskCore;
import com.example.claimsdesk.core.users.Account;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.scheduling.TaskExecutors;
import io.micronaut.scheduling.annotation.ExecuteOn;
import io.micronaut.security.authentication.Authentication;
import io.micronaut.transaction.annotation.Transactional;

/** {@code GET /api/account}: the person signed in. */
@Controller("/api/account")
@ExecuteOn(TaskExecutors.BLOCKING)
class AccountController {

    private final ClaimsDeskCore core;

    AccountController(ClaimsDeskCore core) {
        this.core = core;
    }

    @Get
    @Transactional(readOnly = true)
    Account account(Authentication authentication) {
        return core.userService().account(authentication.getName());
    }
}
