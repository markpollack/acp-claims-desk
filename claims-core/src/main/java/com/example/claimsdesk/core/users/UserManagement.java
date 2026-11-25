package com.example.claimsdesk.core.users;

import com.example.claimsdesk.agent.Actor;
import com.example.claimsdesk.core.AuthoritiesConstants;
import com.example.claimsdesk.core.Page;
import com.example.claimsdesk.core.PageRequest;
import com.example.claimsdesk.core.Roles;
import com.example.claimsdesk.core.Transactions;
import com.example.claimsdesk.core.data.UserRepository;
import com.example.claimsdesk.core.domain.User;
import com.example.claimsdesk.core.error.BadRequestException;
import com.example.claimsdesk.core.users.dto.AdminUserDTO;
import com.example.claimsdesk.core.users.dto.UserDTO;
import java.util.List;
import java.util.Optional;

/**
 * The administrator's user management, behind {@code /api/admin/users} ({@code ROLE_ADMIN} only), and the list of
 * activated users the entity screens pick from, {@code /api/users} (anyone signed in).
 */
public class UserManagement {

    /** What the user management list may be sorted by. */
    public static final List<String> MANAGED_SORT = List.of(
        "id",
        "login",
        "firstName",
        "lastName",
        "email",
        "activated",
        "langKey",
        "createdBy",
        "createdDate",
        "lastModifiedBy",
        "lastModifiedDate"
    );

    /** What the public user list may be sorted by. */
    public static final List<String> PUBLIC_SORT = List.of("id", "login", "firstName", "lastName", "email", "activated", "langKey");

    private final Transactions tx;
    private final UserService userService;
    private final UserRepository userRepository;
    private final AccountMail mail;

    public UserManagement(Transactions tx, UserService userService, UserRepository userRepository, AccountMail mail) {
        this.tx = tx;
        this.userService = userService;
        this.userRepository = userRepository;
        this.mail = mail;
    }

    /**
     * Creates a user, activated, with a random password and a reset key, and sends the creation e-mail.
     *
     * @throws BadRequestException {@code idexists} if the user already has an id
     * @throws UsernameAlreadyUsedException if the login is taken
     * @throws EmailAlreadyUsedException if the e-mail is taken
     */
    public User create(AdminUserDTO userDTO, Actor actor) {
        Roles.require(actor, AuthoritiesConstants.ADMIN);
        if (userDTO.getId() != null) {
            throw new BadRequestException("A new user cannot already have an ID", "userManagement", "idexists");
        }
        // Lowercase the user login before comparing with database
        if (tx.read(() -> userRepository.findOneByLogin(userDTO.getLogin().toLowerCase())).isPresent()) {
            throw new UsernameAlreadyUsedException();
        }
        if (tx.read(() -> userRepository.findOneByEmailIgnoreCase(userDTO.getEmail())).isPresent()) {
            throw new EmailAlreadyUsedException();
        }
        User newUser = userService.createUser(userDTO);
        mail.sendCreationEmail(newUser);
        return newUser;
    }

    /**
     * Updates a user.
     *
     * @throws EmailAlreadyUsedException if another user has the e-mail
     * @throws UsernameAlreadyUsedException if another user has the login
     */
    public Optional<AdminUserDTO> update(AdminUserDTO userDTO, Actor actor) {
        Roles.require(actor, AuthoritiesConstants.ADMIN);
        Optional<User> existingUser = tx.read(() -> userRepository.findOneByEmailIgnoreCase(userDTO.getEmail()));
        if (existingUser.isPresent() && !existingUser.orElseThrow().getId().equals(userDTO.getId())) {
            throw new EmailAlreadyUsedException();
        }
        existingUser = tx.read(() -> userRepository.findOneByLogin(userDTO.getLogin().toLowerCase()));
        if (existingUser.isPresent() && !existingUser.orElseThrow().getId().equals(userDTO.getId())) {
            throw new UsernameAlreadyUsedException();
        }
        return userService.updateUser(userDTO);
    }

    /** A page of all users. The caller checks the sort first ({@link #MANAGED_SORT}). */
    public Page<AdminUserDTO> all(PageRequest request, Actor actor) {
        Roles.require(actor, AuthoritiesConstants.ADMIN);
        return userService.getAllManagedUsers(request);
    }

    public Optional<AdminUserDTO> one(String login, Actor actor) {
        Roles.require(actor, AuthoritiesConstants.ADMIN);
        return userService.getUserWithAuthoritiesByLogin(login).map(AdminUserDTO::new);
    }

    public void delete(String login, Actor actor) {
        Roles.require(actor, AuthoritiesConstants.ADMIN);
        userService.deleteUser(login);
    }

    /** A page of the activated users, for anyone signed in. The caller checks the sort first ({@link #PUBLIC_SORT}). */
    public Page<UserDTO> publicUsers(PageRequest request) {
        return userService.getAllPublicUsers(request);
    }
}
