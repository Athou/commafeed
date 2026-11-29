package com.commafeed.security.identity;

import com.commafeed.backend.dao.UnitOfWork;
import com.commafeed.backend.model.User;
import com.commafeed.backend.model.UserRole.Role;
import com.commafeed.backend.service.UserService;
import com.commafeed.security.SessionPrincipal;

import io.quarkus.security.AuthenticationFailedException;
import io.quarkus.security.identity.AuthenticationRequestContext;
import io.quarkus.security.identity.IdentityProvider;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.identity.request.TokenAuthenticationRequest;
import io.quarkus.security.runtime.QuarkusPrincipal;
import io.quarkus.security.runtime.QuarkusSecurityIdentity;
import io.smallrye.mutiny.Uni;

import jakarta.inject.Singleton;

import lombok.RequiredArgsConstructor;

import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

@RequiredArgsConstructor
@Singleton
public class DatabaseApiKeyIdentityProvider implements IdentityProvider<TokenAuthenticationRequest> {

    public static final String TOKEN_TYPE = "apiKey";

    private final UnitOfWork unitOfWork;
    private final UserService userService;

    @Override
    public Class<TokenAuthenticationRequest> getRequestType() {
        return TokenAuthenticationRequest.class;
    }

    @Override
    public Uni<SecurityIdentity> authenticate(
            TokenAuthenticationRequest request, AuthenticationRequestContext context) {
        // let other providers (e.g. oidc) handle their own tokens
        if (!TOKEN_TYPE.equals(request.getToken().getType())) {
            return Uni.createFrom().nullItem();
        }

        return context.runBlocking(() -> {
            Optional<User> user = unitOfWork.call(() -> userService.login(request.getToken().getToken()));
            if (user.isEmpty()) {
                throw new AuthenticationFailedException("could not find a user with this api key");
            }

            Set<Role> roles = unitOfWork.call(() -> userService.getRoles(user.get()));
            return QuarkusSecurityIdentity.builder()
                    .setPrincipal(new QuarkusPrincipal(SessionPrincipal.of(user.get()).toName()))
                    .addRoles(roles.stream().map(Enum::name).collect(Collectors.toSet()))
                    .build();
        });
    }
}
