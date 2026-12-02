package com.commafeed.integration.servlet;

import com.commafeed.TestConstants;

import io.quarkus.test.common.WithTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import io.quarkus.test.oidc.server.OidcWiremockTestResource;
import io.restassured.RestAssured;
import io.restassured.filter.cookie.CookieFilter;

import org.apache.hc.core5.http.HttpStatus;
import org.junit.jupiter.api.Test;

import java.util.Map;

/** Logout when the logout endpoint of the provider is not used */
@QuarkusTest
@TestProfile(OidcLocalLogoutIT.OidcLocalLogoutProfile.class)
@WithTestResource(OidcWiremockTestResource.class)
class OidcLocalLogoutIT extends BaseOidcIT {

    @Test
    void logoutClearsOidcSession() throws Exception {
        initialSetup(TestConstants.ADMIN_USERNAME, TestConstants.ADMIN_PASSWORD);

        CookieFilter cookies = oidcLogin();
        profile(cookies);

        RestAssured.given()
                .filter(cookies)
                .redirects()
                .follow(false)
                .get("logout")
                .then()
                .statusCode(HttpStatus.SC_TEMPORARY_REDIRECT);

        assertNotLoggedIn(cookies);
    }

    public static class OidcLocalLogoutProfile extends OidcProfile {
        @Override
        protected Map<String, String> additionalConfigOverrides() {
            return Map.of("quarkus.oidc.logout.path", "");
        }
    }
}
