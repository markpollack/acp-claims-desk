package com.example.claimsdesk.web.rest;

import com.example.claimsdesk.core.users.AccountException;
import com.example.claimsdesk.core.users.AccountService;
import com.example.claimsdesk.core.users.dto.AdminUserDTO;
import com.example.claimsdesk.core.users.dto.KeyAndPasswordVM;
import com.example.claimsdesk.core.users.dto.ManagedUserVM;
import com.example.claimsdesk.core.users.dto.PasswordChangeDTO;
import com.example.claimsdesk.security.SecurityUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * The current user's account: register, activate, read and save it, change and reset the password. The core's
 * {@link AccountService} decides; the person signed in is Spring Security's principal.
 */
@RestController
@RequestMapping("/api")
@Validated
public class AccountResource {

    private static final Logger LOG = LoggerFactory.getLogger(AccountResource.class);

    private final AccountService accountService;

    public AccountResource(AccountService accountService) {
        this.accountService = accountService;
    }

    /** {@code POST /register}: registers a new user; 201, or 400 if the password, login or e-mail is refused. */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public void registerAccount(@Valid @RequestBody ManagedUserVM managedUserVM) {
        LOG.debug("REST request to register account");
        accountService.register(managedUserVM);
    }

    /** {@code GET /activate?key=}: activates the registered user; 400 if no user has the key. */
    @GetMapping("/activate")
    public void activateAccount(@RequestParam(value = "key") String key) {
        LOG.debug("REST request to activate account");
        accountService.activate(key);
    }

    /** {@code GET /account}: the current user. */
    @GetMapping("/account")
    public AdminUserDTO getAccount() {
        LOG.debug("REST request to get account");
        return accountService.account(currentLogin("User could not be found"));
    }

    /** {@code POST /account}: changes the current user's name, e-mail, language and image. */
    @PostMapping("/account")
    public void saveAccount(@Valid @RequestBody AdminUserDTO userDTO) {
        LOG.debug("REST request to save account");
        accountService.save(currentLogin("Current user login not found"), userDTO);
    }

    /** {@code POST /account/change-password}: changes the current user's password. */
    @PostMapping(path = "/account/change-password")
    public void changePassword(@RequestBody PasswordChangeDTO passwordChangeDto) {
        LOG.debug("REST request to change password");
        accountService.changePassword(currentLogin("Current user login not found"), passwordChangeDto);
    }

    /** {@code POST /account/reset-password/init}: e-mails a reset key, if an activated user has the e-mail. */
    @PostMapping(path = "/account/reset-password/init")
    public void requestPasswordReset(@RequestBody @Email @Size(min = 5, max = 254) String mail) {
        LOG.debug("REST request to request password reset");
        accountService.requestPasswordReset(mail);
    }

    /** {@code POST /account/reset-password/finish}: sets the new password with the reset key. */
    @PostMapping(path = "/account/reset-password/finish")
    public void finishPasswordReset(@RequestBody KeyAndPasswordVM keyAndPassword) {
        accountService.finishPasswordReset(keyAndPassword);
    }

    private static String currentLogin(String otherwise) {
        return SecurityUtils.getCurrentUserLogin().orElseThrow(() -> new AccountException(otherwise));
    }
}
