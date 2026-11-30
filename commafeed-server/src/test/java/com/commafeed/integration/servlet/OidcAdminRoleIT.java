package com.commafeed.integration.servlet;

import com.commafeed.TestConstants;

import io.quarkus.test.common.WithTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import io.quarkus.test.oidc.server.OidcWiremockTestResource;
import io.restassured.filter.cookie.CookieFilter;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.Map;

/** The wiremock oidc provider gives the "user" and "admin" roles to its user */
@QuarkusTest
@TestProfile(OidcAdminRoleIT.OidcAdminRoleProfile.class)
@WithTestResource(OidcWiremockTestResource.class)
class OidcAdminRoleIT extends BaseOidcIT {

    @Test
    void loginGrantsAdminRole() throws Exception {
        initialSetup(TestConstants.ADMIN_USERNAME, TestConstants.ADMIN_PASSWORD);

        CookieFilter cookies = oidcLogin();
        Assertions.assertTrue(profile(cookies).isAdmin());
        assertIsAdmin(cookies, true);
    }

    @Test
    void loginRestoresAdminRoleRevokedInCommaFeed() throws Exception {
        initialSetup(TestConstants.ADMIN_USERNAME, TestConstants.ADMIN_PASSWORD);

        saveUser(profile(oidcLogin()), true, false);

        CookieFilter cookies = oidcLogin();
        Assertions.assertTrue(profile(cookies).isAdmin());
        assertIsAdmin(cookies, true);
    }

    public static class OidcAdminRoleProfile extends OidcProfile {
        @Override
        protected Map<String, String> additionalConfigOverrides() {
            return Map.of("commafeed.oidc.admin-role", "admin");
        }
    }
}
