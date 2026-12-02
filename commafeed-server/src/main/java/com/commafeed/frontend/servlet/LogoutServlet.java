package com.commafeed.frontend.servlet;

import com.commafeed.security.CookieService;

import io.quarkus.oidc.OidcSession;
import io.quarkus.oidc.runtime.OidcConfig;

import jakarta.annotation.security.PermitAll;
import jakarta.inject.Singleton;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.NewCookie;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;

import lombok.RequiredArgsConstructor;

import org.eclipse.microprofile.openapi.annotations.Operation;

@RequiredArgsConstructor
@Path("/logout")
@PermitAll
@Singleton
public class LogoutServlet {

    private final UriInfo uri;
    private final CookieService cookieService;
    private final OidcSession oidcSession;
    private final OidcConfig oidcConfig;

    @GET
    @Operation(hidden = true)
    public Response get() {
        // when quarkus.oidc.logout.path is set, quarkus handles the logout of oidc sessions before we get here
        // when it is not (e.g. the provider has no logout endpoint), we need to clear the oidc session ourselves
        boolean oidcEnabled = oidcConfig.namedTenants().get(OidcConfig.DEFAULT_TENANT_KEY).tenantEnabled();
        if (oidcEnabled) {
            oidcSession.logout().await().indefinitely();
        }

        NewCookie removeCookie = cookieService.buildLogoutCookie();
        return Response.temporaryRedirect(uri.getBaseUri()).cookie(removeCookie).build();
    }
}
