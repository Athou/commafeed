package com.commafeed.frontend.resource;

import com.commafeed.CommaFeedConfiguration;
import com.commafeed.CommaFeedVersion;
import com.commafeed.backend.HttpGetter;
import com.commafeed.backend.HttpGetter.HttpResult;
import com.commafeed.backend.feed.ImageProxyUrl;
import com.commafeed.backend.service.db.DatabaseStartupService;
import com.commafeed.frontend.model.PrivateServerInfo;
import com.commafeed.frontend.model.PublicServerInfo;
import com.commafeed.security.Roles;

import io.quarkus.oidc.runtime.OidcConfig;

import jakarta.annotation.security.PermitAll;
import jakarta.annotation.security.RolesAllowed;
import jakarta.inject.Singleton;
import jakarta.transaction.Transactional;
import jakarta.ws.rs.Consumes;
import jakarta.ws.rs.GET;
import jakarta.ws.rs.Path;
import jakarta.ws.rs.Produces;
import jakarta.ws.rs.QueryParam;
import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import jakarta.ws.rs.core.Response.Status;

import lombok.RequiredArgsConstructor;

import org.eclipse.microprofile.openapi.annotations.Operation;
import org.eclipse.microprofile.openapi.annotations.parameters.Parameter;
import org.eclipse.microprofile.openapi.annotations.tags.Tag;

@Path("/rest/server")
@Produces(MediaType.APPLICATION_JSON)
@Consumes(MediaType.APPLICATION_JSON)
@RequiredArgsConstructor
@Singleton
@Tag(name = "Server")
public class ServerREST {

    private final HttpGetter httpGetter;
    private final CommaFeedConfiguration config;
    private final OidcConfig oidcConfig;
    private final CommaFeedVersion version;
    private final DatabaseStartupService databaseStartupService;

    @Path("/get")
    @GET
    @PermitAll
    @Transactional
    @Operation(
            summary = "Get public server infos",
            description = "Get server infos available to everyone, including anonymous users")
    public PublicServerInfo getPublicServerInfos() {
        PublicServerInfo infos = new PublicServerInfo();
        infos.setAllowRegistrations(config.users().allowRegistrations());
        infos.setEmailAddressRequired(config.users().emailAddressRequired());
        infos.setSmtpEnabled(config.passwordRecoveryEnabled());
        infos.setDemoAccountEnabled(config.users().createDemoAccount());
        infos.setInitialSetupRequired(databaseStartupService.isInitialSetupRequired());
        infos.setMinimumPasswordLength(config.users().minimumPasswordLength());
        infos.setOidcEnabled(oidcConfig.namedTenants().get(OidcConfig.DEFAULT_TENANT_KEY).tenantEnabled());
        return infos;
    }

    @Path("/getPrivate")
    @GET
    @RolesAllowed(Roles.USER)
    @Transactional
    @Operation(summary = "Get private server infos", description = "Get server infos only available to logged in users")
    public PrivateServerInfo getPrivateServerInfos() {
        PrivateServerInfo infos = new PrivateServerInfo();
        infos.setAnnouncement(config.announcement().orElse(null));
        infos.setVersion(version.getVersion());
        infos.setGitCommit(version.getGitCommit());
        infos.setWebsocketEnabled(config.websocket().enabled());
        infos.setWebsocketPingInterval(config.websocket().pingInterval().toMillis());
        infos.setTreeReloadInterval(config.websocket().treeReloadInterval().toMillis());
        infos.setForceRefreshCooldownDuration(config.feedRefresh().forceRefreshCooldownDuration().toMillis());
        infos.setPushNotificationsEnabled(config.pushNotifications().enabled());
        return infos;
    }

    @Path("/proxy")
    @GET
    @RolesAllowed(Roles.USER)
    @Transactional
    @Operation(summary = "proxy image")
    @Produces("image/png")
    public Response getProxiedImage(
            @Parameter(description = "image url", required = true) @QueryParam("u") String url) {
        if (!config.imageProxyEnabled()) {
            return Response.status(Status.FORBIDDEN).build();
        }

        url = ImageProxyUrl.decode(url);
        try {
            HttpResult result = httpGetter.get(url);
            return Response.ok(result.content()).build();
        } catch (Exception e) {
            return Response.status(Status.SERVICE_UNAVAILABLE).entity(e.getMessage()).build();
        }
    }
}
