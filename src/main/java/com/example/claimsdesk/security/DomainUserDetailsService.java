package com.example.claimsdesk.security;

import com.example.claimsdesk.core.domain.Authority;
import com.example.claimsdesk.core.domain.User;
import com.example.claimsdesk.core.users.LoginRefusedException;
import com.example.claimsdesk.core.users.UserService;
import java.util.Collection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

/**
 * Spring Security's view of who may sign in: the core decides ({@link UserService#loginUser}); this turns its answer
 * into Spring's {@link UserDetails}, and Spring checks the password with the same BCrypt encoder.
 */
@Component("userDetailsService")
public class DomainUserDetailsService implements UserDetailsService {

    private static final Logger LOG = LoggerFactory.getLogger(DomainUserDetailsService.class);

    private final UserService userService;

    public DomainUserDetailsService(UserService userService) {
        this.userService = userService;
    }

    @Override
    public UserDetails loadUserByUsername(final String login) {
        LOG.debug("Authenticating {}", login);
        try {
            return UserWithId.fromUser(userService.loginUser(login));
        } catch (LoginRefusedException e) {
            if (e.notActivated()) {
                throw new UserNotActivatedException(e.getMessage());
            }
            throw new UsernameNotFoundException(e.getMessage());
        }
    }

    public static class UserWithId extends org.springframework.security.core.userdetails.User {

        private final Long id;

        public UserWithId(String login, String password, Collection<? extends GrantedAuthority> authorities, Long id) {
            super(login, password, authorities);
            this.id = id;
        }

        public Long getId() {
            return id;
        }

        @Override
        public boolean equals(Object obj) {
            return super.equals(obj);
        }

        @Override
        public int hashCode() {
            return super.hashCode();
        }

        public static UserWithId fromUser(User user) {
            return new UserWithId(
                user.getLogin(),
                user.getPassword(),
                user.getAuthorities().stream().map(Authority::getName).map(SimpleGrantedAuthority::new).toList(),
                user.getId()
            );
        }
    }
}
