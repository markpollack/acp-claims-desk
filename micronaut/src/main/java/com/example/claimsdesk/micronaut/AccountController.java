package com.example.claimsdesk.micronaut;

import com.example.claimsdesk.core.users.AccountService;
import com.example.claimsdesk.core.users.dto.AdminUserDTO;
import io.micronaut.http.annotation.Controller;
import io.micronaut.http.annotation.Get;
import io.micronaut.scheduling.TaskExecutors;
import io.micronaut.scheduling.annotation.ExecuteOn;
import io.micronaut.security.authentication.Authentication;
import io.micronaut.transaction.annotation.Transactional;

/** {@code GET /api/account}: the person signed in, from the core's {@link AccountService}. */
@Controller("/api/account")
@ExecuteOn(TaskExecutors.BLOCKING)
class AccountController {

    private final AccountService accountService;

    AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    @Get
    @Transactional(readOnly = true)
    AdminUserDTO account(Authentication authentication) {
        return accountService.account(authentication.getName());
    }
}
