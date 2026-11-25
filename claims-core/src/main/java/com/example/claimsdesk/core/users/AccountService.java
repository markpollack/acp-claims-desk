package com.example.claimsdesk.core.users;

import com.example.claimsdesk.core.Transactions;
import com.example.claimsdesk.core.data.UserRepository;
import com.example.claimsdesk.core.domain.User;
import com.example.claimsdesk.core.users.dto.AdminUserDTO;
import com.example.claimsdesk.core.users.dto.KeyAndPasswordVM;
import com.example.claimsdesk.core.users.dto.ManagedUserVM;
import com.example.claimsdesk.core.users.dto.PasswordChangeDTO;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Each person's own account, behind {@code /api/register}, {@code /api/activate} and {@code /api/account/**}:
 * registering, activating, reading and changing their account and password, and resetting a forgotten password. The
 * person signed in ({@code login}) comes from the application's authenticated principal.
 */
public class AccountService {

    private static final Logger LOG = LoggerFactory.getLogger(AccountService.class);

    private final Transactions tx;
    private final UserService userService;
    private final UserRepository userRepository;
    private final AccountMail mail;
    private final PasswordHasher passwordHasher;

    public AccountService(
        Transactions tx,
        UserService userService,
        UserRepository userRepository,
        AccountMail mail,
        PasswordHasher passwordHasher
    ) {
        this.tx = tx;
        this.userService = userService;
        this.userRepository = userRepository;
        this.mail = mail;
        this.passwordHasher = passwordHasher;
    }

    /**
     * Registers a new, not yet activated, user and sends the activation e-mail.
     *
     * @throws InvalidPasswordException if the password is too short or too long
     * @throws UsernameAlreadyUsedException if the login is taken by an activated user
     * @throws EmailAlreadyUsedException if the e-mail is taken by an activated user
     */
    public void register(ManagedUserVM managedUserVM) {
        if (isPasswordLengthInvalid(managedUserVM.getPassword())) {
            throw new InvalidPasswordException();
        }
        User user = userService.registerUser(managedUserVM, managedUserVM.getPassword());
        mail.sendActivationEmail(user);
    }

    /** @throws AccountException if no user has this activation key */
    public void activate(String key) {
        if (userService.activateRegistration(key).isEmpty()) {
            throw new AccountException("No user was found for this activation key");
        }
    }

    /** @throws AccountException if the person signed in is not a user */
    public AdminUserDTO account(String login) {
        return userService
            .getUserWithAuthoritiesByLogin(login)
            .map(AdminUserDTO::new)
            .orElseThrow(() -> new AccountException("User could not be found"));
    }

    /**
     * Changes the signed-in person's name, e-mail, language and image.
     *
     * @throws EmailAlreadyUsedException if another user has the e-mail
     * @throws AccountException if the person signed in is not a user
     */
    public void save(String login, AdminUserDTO userDTO) {
        Optional<User> existingUser = tx.read(() -> userRepository.findOneByEmailIgnoreCase(userDTO.getEmail()));
        if (existingUser.isPresent() && !existingUser.orElseThrow().getLogin().equalsIgnoreCase(login)) {
            throw new EmailAlreadyUsedException();
        }
        if (tx.read(() -> userRepository.findOneByLogin(login)).isEmpty()) {
            throw new AccountException("User could not be found");
        }
        userService.updateUser(
            login,
            userDTO.getFirstName(),
            userDTO.getLastName(),
            userDTO.getEmail(),
            userDTO.getLangKey(),
            userDTO.getImageUrl()
        );
    }

    /** @throws InvalidPasswordException if the new password's length is invalid, or the current password is wrong */
    public void changePassword(String login, PasswordChangeDTO passwordChange) {
        if (isPasswordLengthInvalid(passwordChange.getNewPassword())) {
            throw new InvalidPasswordException();
        }
        userService.changePassword(login, passwordChange.getCurrentPassword(), passwordChange.getNewPassword());
    }

    /** Sends a reset e-mail if an activated user has this e-mail; says nothing either way, so no one can probe e-mails. */
    public void requestPasswordReset(String mailAddress) {
        Optional<User> user = userService.requestPasswordReset(mailAddress);
        if (user.isPresent()) {
            mail.sendPasswordResetMail(user.orElseThrow());
        } else {
            // Pretend the request has been successful to prevent checking which emails really exist
            // but log that an invalid attempt has been made
            LOG.warn("Password reset requested for non existing mail");
        }
    }

    /**
     * Sets a new password with the reset key from the e-mail.
     *
     * @throws InvalidPasswordException if the new password's length is invalid
     * @throws AccountException if no user has this reset key, or it is more than a day old
     */
    public void finishPasswordReset(KeyAndPasswordVM keyAndPassword) {
        if (isPasswordLengthInvalid(keyAndPassword.getNewPassword())) {
            throw new InvalidPasswordException();
        }
        Optional<User> user = userService.completePasswordReset(keyAndPassword.getNewPassword(), keyAndPassword.getKey());
        if (user.isEmpty()) {
            // Dummy hash to prevent reset-key enumeration via response-time timing attack:
            // mirrors the bcrypt cost of a successful path so both branches take equal time.
            passwordHasher.encode(keyAndPassword.getNewPassword());
            throw new AccountException("No user was found for this reset key");
        }
    }

    private static boolean isPasswordLengthInvalid(String password) {
        return (
            password == null ||
            password.isEmpty() ||
            password.length() < ManagedUserVM.PASSWORD_MIN_LENGTH ||
            password.length() > ManagedUserVM.PASSWORD_MAX_LENGTH
        );
    }
}
