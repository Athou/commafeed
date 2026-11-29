package com.commafeed.security.mechanism;

import com.commafeed.security.identity.DatabaseApiKeyIdentityProvider;

import io.quarkus.security.credential.TokenCredential;
import io.quarkus.security.identity.IdentityProviderManager;
import io.quarkus.security.identity.SecurityIdentity;
import io.quarkus.security.identity.request.AuthenticationRequest;
import io.quarkus.security.identity.request.TokenAuthenticationRequest;
import io.quarkus.vertx.http.runtime.security.ChallengeData;
import io.quarkus.vertx.http.runtime.security.HttpAuthenticationMechanism;
import io.smallrye.mutiny.Uni;
import io.vertx.ext.web.RoutingContext;

import jakarta.inject.Singleton;

import java.util.Optional;
import java.util.Set;

@Singleton
public class ApiKeyAuthenticationMechanism implements HttpAuthenticationMechanism {

    /** name of the query parameter containing the api key */
    public static final String API_KEY_PARAM = "apiKey";

    @Override
    public Uni<SecurityIdentity> authenticate(RoutingContext context, IdentityProviderManager identityProviderManager) {
        // only authorize api key for GET requests
        if (!context.request().method().name().equals("GET")) {
            return Uni.createFrom().optional(Optional.empty());
        }

        String apiKey = context.request().getParam(API_KEY_PARAM);
        if (apiKey == null) {
            return Uni.createFrom().optional(Optional.empty());
        }

        TokenCredential token = new TokenCredential(apiKey, DatabaseApiKeyIdentityProvider.TOKEN_TYPE);
        TokenAuthenticationRequest request = new TokenAuthenticationRequest(token);
        return identityProviderManager.authenticate(request);
    }

    @Override
    public Uni<ChallengeData> getChallenge(RoutingContext context) {
        return Uni.createFrom().optional(Optional.empty());
    }

    @Override
    public Set<Class<? extends AuthenticationRequest>> getCredentialTypes() {
        return Set.of(TokenAuthenticationRequest.class);
    }
}
