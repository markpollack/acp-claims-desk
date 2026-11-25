package com.example.claimsdesk.web.rest;

import com.example.claimsdesk.core.ClaimsDeskCore;
import com.example.claimsdesk.core.users.Account;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** {@code GET /api/account}: the person signed in. */
@RestController
public class AccountResource {

    private final ClaimsDeskCore core;

    public AccountResource(ClaimsDeskCore core) {
        this.core = core;
    }

    @GetMapping("/api/account")
    @Transactional(readOnly = true)
    public Account account(Authentication authentication) {
        return core.userService().account(authentication.getName());
    }
}
