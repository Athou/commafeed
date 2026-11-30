package com.commafeed.frontend.servlet;

import jakarta.inject.Singleton;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.UriInfo;

import lombok.RequiredArgsConstructor;

import org.eclipse.microprofile.openapi.annotations.Operation;

/**
 * Oidc callback, we only get here once logged in. Permissions for this servlet are configured in application.properties
 */
@RequiredArgsConstructor
@Path("/oidc/login")
@Singleton
public class OidcLoginServlet {

    private final UriInfo uri;

    @GET
    @Operation(hidden = true)
    public Response get() {
        return Response.temporaryRedirect(uri.getBaseUri()).build();
    }
}
