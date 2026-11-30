package com.commafeed.security.identity;

import com.commafeed.CommaFeedConfiguration;
import com.commafeed.backend.dao.UnitOfWork;
import com.commafeed.backend.dao.UserDAO;
import com.commafeed.backend.dao.UserRoleDAO;
import com.commafeed.backend.model.User;
import com.commafeed.backend.model.UserRole;
import com.commafeed.backend.model.UserRole.Role;
import com.commafeed.backend.service.UserService;
import com.commafeed.backend.service.db.DatabaseStartupService;
import com.commafeed.security.SessionPrincipal;

import io.quarkus.security.AuthenticationFailedException;
import io.quarkus.security.identity.AuthenticationRequestContext;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.identity.SecurityIdentityAugmentor;
import io.quarkus.security.runtime.QuarkusPrincipal;
import io.quarkus.security.runtime.QuarkusSecurityIdentity;
import io.smallrye.mutiny.Uni;

import jakarta.inject.Singleton;

import lombok.RequiredArgsConstructor;

import org.eclipse.microprofile.jwt.JsonWebToken;

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

/** Maps an OIDC identity to a CommaFeed user, creating the user on first login. */
@RequiredArgsConstructor
@Singleton
public class OidcIdentityAugmentor implements SecurityIdentityAugmentor {

    private final UnitOfWork unitOfWork;
    private final UserDAO userDAO;
    private final UserRoleDAO userRoleDAO;
    private final UserService userService;
    private final DatabaseStartupService databaseStartupService;
    private final CommaFeedConfiguration config;

    @Override
    public Uni<SecurityIdentity> augment(SecurityIdentity identity, AuthenticationRequestContext context) {
        if (!(identity.getPrincipal() instanceof JsonWebToken jwt)) {
            return Uni.createFrom().item(identity);
        }

        String issuer = jwt.getIssuer();
        String subject = jwt.getSubject();
        String name = jwt.getName();
        if (issuer == null || subject == null || name == null) {
            return Uni.createFrom()
                    .failure(new AuthenticationFailedException("missing iss, sub or name claim in oidc token"));
        }

        return context.runBlocking(() ->
                unitOfWork.call(() -> {
                    User user = userDAO.findByOidcIdentity(issuer, subject);
                    if (user == null) {
                        if (databaseStartupService.isInitialSetupRequired()) {
                            throw new AuthenticationFailedException("initial setup required");
                        }
                        if (userDAO.findByName(name) != null) {
                            throw new AuthenticationFailedException("name already taken");
                        }

                        user = userService.register(name, UUID.randomUUID().toString(), null, List.of(Role.USER), true);
                        user.setOidcIssuer(issuer);
                        user.setOidcSubject(subject);
                    }
                    if (user.isDisabled()) {
                        throw new AuthenticationFailedException("user disabled");
                    }

                    syncAdminRole(identity, user);
                    userService.performPostLoginActivities(user);
                    return QuarkusSecurityIdentity.builder()
                            .setPrincipal(new QuarkusPrincipal(SessionPrincipal.of(user).toName()))
                            .addRoles(userService.getRoles(user).stream().map(Enum::name).collect(Collectors.toSet()))
                            .build();
                }));
    }

    /** grant or revoke the admin role according to the roles of the oidc identity */
    private void syncAdminRole(SecurityIdentity identity, User user) {
        boolean shouldBeAdmin = identity.hasRole(config.oidc().adminRole());
        List<UserRole> adminRoles = userRoleDAO.findAll(user).stream().filter(r -> r.getRole() == Role.ADMIN).toList();
        if (shouldBeAdmin && adminRoles.isEmpty()) {
            userRoleDAO.persist(new UserRole(user, Role.ADMIN));
        } else if (!shouldBeAdmin && !adminRoles.isEmpty()) {
            userRoleDAO.delete(adminRoles);
        }
    }
}
