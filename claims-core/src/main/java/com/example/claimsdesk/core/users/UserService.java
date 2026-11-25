package com.example.claimsdesk.core.users;

import com.example.claimsdesk.core.data.UserRepository;
import com.example.claimsdesk.core.domain.Authority;
import com.example.claimsdesk.core.domain.User;
import com.example.claimsdesk.core.error.NotFoundException;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * The people: who may sign in, and each person's own account. The users are fixed sample users; there is no
 * registration, password reset or user management. The application passes in the login from its own authenticated
 * principal.
 */
public class UserService {

    private final UserRepository userRepository;
    private final PasswordHasher passwords;

    public UserService(UserRepository userRepository, PasswordHasher passwords) {
        this.userRepository = userRepository;
        this.passwords = passwords;
    }

    /**
     * Who signs in with this login (or e-mail) and password, with their authorities. The application then issues its
     * token for them.
     *
     * @throws LoginRefusedException if there is no such user, the user is not activated, or the password is wrong
     */
    public User signIn(String login, String password) {
        User user = (login.matches("[^@\\s]+@[^@\\s]+")
                ? userRepository.findOneWithAuthoritiesByEmailIgnoreCase(login)
                : userRepository.findOneWithAuthoritiesByLogin(login.toLowerCase(Locale.ENGLISH))
        ).orElseThrow(() -> new LoginRefusedException("No user " + login));
        if (!user.isActivated()) {
            throw new LoginRefusedException("User " + login + " was not activated");
        }
        if (password == null || !passwords.matches(password, user.getPassword())) {
            throw new LoginRefusedException("Bad credentials for " + login);
        }
        return user;
    }

    /**
     * The signed-in person's own account, {@code GET /api/account}.
     *
     * @throws NotFoundException if there is no such user
     */
    public Account account(String login) {
        return userRepository
            .findOneWithAuthoritiesByLogin(login)
            .map(UserService::account)
            .orElseThrow(() -> new NotFoundException("User could not be found"));
    }

    private static Account account(User user) {
        return new Account(
            user.getId(),
            user.getLogin(),
            user.getFirstName(),
            user.getLastName(),
            user.getEmail(),
            user.getImageUrl(),
            user.isActivated(),
            user.getLangKey(),
            user.getCreatedBy(),
            user.getCreatedDate(),
            user.getLastModifiedBy(),
            user.getLastModifiedDate(),
            user.getAuthorities().stream().map(Authority::getName).collect(Collectors.toSet())
        );
    }
}
