package com.example.claimsdesk.core.users;

import com.example.claimsdesk.core.AuthoritiesConstants;
import com.example.claimsdesk.core.Constants;
import com.example.claimsdesk.core.Page;
import com.example.claimsdesk.core.PageRequest;
import com.example.claimsdesk.core.Transactions;
import com.example.claimsdesk.core.data.AuthorityRepository;
import com.example.claimsdesk.core.data.UserRepository;
import com.example.claimsdesk.core.domain.Authority;
import com.example.claimsdesk.core.domain.User;
import com.example.claimsdesk.core.users.dto.AdminUserDTO;
import com.example.claimsdesk.core.users.dto.UserDTO;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The users: registration and activation, password reset, the administrator's user management, each person's own
 * account, and who may sign in. The person acting is passed in by the application, from its own authenticated
 * principal.
 */
public class UserService {

    private static final Logger LOG = LoggerFactory.getLogger(UserService.class);

    private final Transactions tx;

    private final UserRepository userRepository;

    private final PasswordHasher passwordHasher;

    private final AuthorityRepository authorityRepository;

    public UserService(
        Transactions tx,
        UserRepository userRepository,
        PasswordHasher passwordHasher,
        AuthorityRepository authorityRepository
    ) {
        this.tx = tx;
        this.userRepository = userRepository;
        this.passwordHasher = passwordHasher;
        this.authorityRepository = authorityRepository;
    }

    public Optional<User> activateRegistration(String key) {
        LOG.debug("Activating user for activation key {}", key);
        return tx.write(() ->
            userRepository.findOneByActivationKey(key).map(user -> {
                // activate given user for the registration key.
                user.setActivated(true);
                user.setActivationKey(null);
                LOG.debug("Activated user: {}", user);
                return user;
            })
        );
    }

    public Optional<User> completePasswordReset(String newPassword, String key) {
        LOG.debug("Reset user password for reset key {}", key);
        return tx.write(() ->
            userRepository
                .findOneByResetKey(key)
                .filter(user -> user.getResetDate().isAfter(Instant.now().minus(1, ChronoUnit.DAYS)))
                .map(user -> {
                    user.setPassword(passwordHasher.encode(newPassword));
                    user.setResetKey(null);
                    user.setResetDate(null);
                    return user;
                })
        );
    }

    public Optional<User> requestPasswordReset(String mail) {
        return tx.write(() ->
            userRepository
                .findOneByEmailIgnoreCase(mail)
                .filter(User::isActivated)
                .map(user -> {
                    user.setResetKey(Keys.generate());
                    user.setResetDate(Instant.now());
                    return user;
                })
        );
    }

    public User registerUser(AdminUserDTO userDTO, String password) {
        return tx.write(() -> {
            userRepository.findOneByLogin(userDTO.getLogin().toLowerCase()).ifPresent(existingUser -> {
                boolean removed = removeNonActivatedUser(existingUser);
                if (!removed) {
                    throw new UsernameAlreadyUsedException();
                }
            });
            userRepository.findOneByEmailIgnoreCase(userDTO.getEmail()).ifPresent(existingUser -> {
                boolean removed = removeNonActivatedUser(existingUser);
                if (!removed) {
                    throw new EmailAlreadyUsedException();
                }
            });
            User newUser = new User();
            String encryptedPassword = passwordHasher.encode(password);
            newUser.setLogin(userDTO.getLogin().toLowerCase());
            // new user gets initially a generated password
            newUser.setPassword(encryptedPassword);
            newUser.setFirstName(userDTO.getFirstName());
            newUser.setLastName(userDTO.getLastName());
            if (userDTO.getEmail() != null) {
                newUser.setEmail(userDTO.getEmail().toLowerCase());
            }
            newUser.setImageUrl(userDTO.getImageUrl());
            newUser.setLangKey(userDTO.getLangKey());
            // new user is not active
            newUser.setActivated(false);
            // new user gets registration key
            newUser.setActivationKey(Keys.generate());
            Set<Authority> authorities = new HashSet<>();
            authorityRepository.findById(AuthoritiesConstants.USER).ifPresent(authorities::add);
            newUser.setAuthorities(authorities);
            userRepository.save(newUser);
            LOG.debug("Created Information for User: {}", newUser);
            return newUser;
        });
    }

    private boolean removeNonActivatedUser(User existingUser) {
        if (existingUser.isActivated()) {
            return false;
        }
        userRepository.delete(existingUser);
        userRepository.flush();
        return true;
    }

    public User createUser(AdminUserDTO userDTO) {
        return tx.write(() -> {
            User user = new User();
            user.setLogin(userDTO.getLogin().toLowerCase());
            user.setFirstName(userDTO.getFirstName());
            user.setLastName(userDTO.getLastName());
            if (userDTO.getEmail() != null) {
                user.setEmail(userDTO.getEmail().toLowerCase());
            }
            user.setImageUrl(userDTO.getImageUrl());
            if (userDTO.getLangKey() == null) {
                user.setLangKey(Constants.DEFAULT_LANGUAGE); // default language
            } else {
                user.setLangKey(userDTO.getLangKey());
            }
            String encryptedPassword = passwordHasher.encode(Keys.generate());
            user.setPassword(encryptedPassword);
            user.setResetKey(Keys.generate());
            user.setResetDate(Instant.now());
            user.setActivated(true);
            if (userDTO.getAuthorities() != null) {
                user.setAuthorities(authorities(userDTO.getAuthorities()));
            }
            userRepository.save(user);
            LOG.debug("Created Information for User: {}", user);
            return user;
        });
    }

    /**
     * Update all information for a specific user, and return the modified user.
     *
     * @param userDTO user to update.
     * @return updated user.
     */
    public Optional<AdminUserDTO> updateUser(AdminUserDTO userDTO) {
        return tx.write(() ->
            userRepository
                .findById(userDTO.getId())
                .map(user -> {
                    user.setLogin(userDTO.getLogin().toLowerCase());
                    user.setFirstName(userDTO.getFirstName());
                    user.setLastName(userDTO.getLastName());
                    if (userDTO.getEmail() != null) {
                        user.setEmail(userDTO.getEmail().toLowerCase());
                    }
                    user.setImageUrl(userDTO.getImageUrl());
                    user.setActivated(userDTO.isActivated());
                    user.setLangKey(userDTO.getLangKey());
                    Set<Authority> managedAuthorities = user.getAuthorities();
                    managedAuthorities.clear();
                    managedAuthorities.addAll(authorities(userDTO.getAuthorities()));
                    userRepository.save(user);
                    LOG.debug("Changed Information for User: {}", user);
                    return user;
                })
                .map(AdminUserDTO::new)
        );
    }

    private Set<Authority> authorities(Set<String> names) {
        return names.stream().map(authorityRepository::findById).flatMap(Optional::stream).collect(Collectors.toSet());
    }

    public void deleteUser(String login) {
        tx.run(() ->
            userRepository.findOneByLogin(login).ifPresent(user -> {
                userRepository.delete(user);
                LOG.debug("Deleted User: {}", user);
            })
        );
    }

    /**
     * Update basic information (first name, last name, email, language) for the person signed in.
     *
     * @param login the person signed in
     */
    public void updateUser(String login, String firstName, String lastName, String email, String langKey, String imageUrl) {
        tx.run(() ->
            userRepository.findOneByLogin(login).ifPresent(user -> {
                user.setFirstName(firstName);
                user.setLastName(lastName);
                if (email != null) {
                    user.setEmail(email.toLowerCase());
                }
                user.setLangKey(langKey);
                user.setImageUrl(imageUrl);
                userRepository.save(user);
                LOG.debug("Changed Information for User: {}", user);
            })
        );
    }

    /**
     * Changes the password of the person signed in.
     *
     * @throws InvalidPasswordException if the current password is not theirs
     */
    public void changePassword(String login, String currentClearTextPassword, String newPassword) {
        tx.run(() ->
            userRepository.findOneByLogin(login).ifPresent(user -> {
                String currentEncryptedPassword = user.getPassword();
                if (!passwordHasher.matches(currentClearTextPassword, currentEncryptedPassword)) {
                    throw new InvalidPasswordException();
                }
                String encryptedPassword = passwordHasher.encode(newPassword);
                user.setPassword(encryptedPassword);
                LOG.debug("Changed password for User: {}", user);
            })
        );
    }

    public Page<AdminUserDTO> getAllManagedUsers(PageRequest request) {
        return tx.read(() -> userRepository.findAll(request).map(AdminUserDTO::new));
    }

    public Page<UserDTO> getAllPublicUsers(PageRequest request) {
        return tx.read(() -> userRepository.findAllByIdNotNullAndActivatedIsTrue(request).map(UserDTO::new));
    }

    public Optional<User> getUserWithAuthoritiesByLogin(String login) {
        return tx.read(() -> userRepository.findOneWithAuthoritiesByLogin(login));
    }

    /** Not activated users should be automatically deleted after 3 days. The application runs it daily, at 01:00. */
    public void removeNotActivatedUsers() {
        tx.run(() ->
            userRepository
                .findAllByActivatedIsFalseAndActivationKeyIsNotNullAndCreatedDateBefore(Instant.now().minus(3, ChronoUnit.DAYS))
                .forEach(user -> {
                    LOG.debug("Deleting not activated user {}", user.getLogin());
                    userRepository.delete(user);
                })
        );
    }

    /** Gets a list of all the authorities. */
    public List<String> getAuthorities() {
        return tx.read(() -> authorityRepository.findAll().stream().map(Authority::getName).toList());
    }

    /**
     * Who signs in with this login or e-mail, with their authorities, if they may sign in. The application then checks
     * the password against the stored hash ({@link PasswordHasher#matches}).
     *
     * @throws LoginRefusedException if there is no such user, or the user has not activated their account
     */
    public User loginUser(String login) {
        return tx.read(() -> {
            if (login.matches("[^@\\s]+@[^@\\s]+")) {
                return activated(
                    login,
                    userRepository
                        .findOneWithAuthoritiesByEmailIgnoreCase(login)
                        .orElseThrow(() -> new LoginRefusedException("User with email " + login + " was not found in the database", false))
                );
            }
            String lowercaseLogin = login.toLowerCase(Locale.ENGLISH);
            return activated(
                lowercaseLogin,
                userRepository
                    .findOneWithAuthoritiesByLogin(lowercaseLogin)
                    .orElseThrow(() -> new LoginRefusedException("User " + lowercaseLogin + " was not found in the database", false))
            );
        });
    }

    private static User activated(String login, User user) {
        if (!user.isActivated()) {
            throw new LoginRefusedException("User " + login + " was not activated", true);
        }
        return user;
    }
}
