package com.commafeed.integration.servlet;

import com.commafeed.TestConstants;
import com.commafeed.frontend.model.PublicServerInfo;
import com.commafeed.frontend.model.UserModel;
import com.commafeed.security.mechanism.ApiKeyAuthenticationMechanism;

import io.quarkus.test.common.WithTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.TestProfile;
import io.quarkus.test.oidc.server.OidcWiremockTestResource;
import io.restassured.RestAssured;
import io.restassured.filter.cookie.CookieFilter;
import io.restassured.http.ContentType;

import jakarta.ws.rs.core.HttpHeaders;

import org.apache.hc.core5.http.HttpStatus;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

@QuarkusTest
@TestProfile(BaseOidcIT.OidcProfile.class)
@WithTestResource(OidcWiremockTestResource.class)
class OidcLoginIT extends BaseOidcIT {

    @Test
    void oidcEnabledInServerInfo() {
        PublicServerInfo info =
                RestAssured.given()
                        .get("rest/server/get")
                        .then()
                        .statusCode(HttpStatus.SC_OK)
                        .extract()
                        .as(PublicServerInfo.class);
        Assertions.assertTrue(info.isOidcEnabled());
    }

    @Test
    void loginCreatesUser() throws Exception {
        initialSetup(TestConstants.ADMIN_USERNAME, TestConstants.ADMIN_PASSWORD);

        CookieFilter cookies = oidcLogin();

        // once logged in, the login endpoint redirects to the app
        RestAssured.given()
                .filter(cookies)
                .redirects()
                .follow(false)
                .get("oidc/login")
                .then()
                .statusCode(HttpStatus.SC_TEMPORARY_REDIRECT)
                .header(HttpHeaders.LOCATION, getBaseUrl());

        // the user has been created and is logged in
        UserModel user = profile(cookies);
        Assertions.assertEquals(OIDC_USER_NAME, user.getName());
        Assertions.assertTrue(user.isEnabled());
        Assertions.assertFalse(user.isAdmin());
        Assertions.assertNull(user.getEmail());
    }

    @Test
    void oidcUserCanGenerateApiKey() throws Exception {
        initialSetup(TestConstants.ADMIN_USERNAME, TestConstants.ADMIN_PASSWORD);

        CookieFilter cookies = oidcLogin();
        Assertions.assertTrue(profile(cookies).isOidc());

        RestAssured.given()
                .filter(cookies)
                .contentType(ContentType.JSON)
                .post("rest/user/profile/apiKey/generate")
                .then()
                .statusCode(HttpStatus.SC_OK);
        String apiKey = profile(cookies).getApiKey();
        Assertions.assertNotNull(apiKey);

        UserModel user =
                RestAssured.given()
                        .queryParam(ApiKeyAuthenticationMechanism.API_KEY_PARAM, apiKey)
                        .get("rest/user/profile")
                        .then()
                        .statusCode(HttpStatus.SC_OK)
                        .extract()
                        .as(UserModel.class);
        Assertions.assertEquals(OIDC_USER_NAME, user.getName());
    }

    @Test
    void loginTwiceReusesUser() throws Exception {
        initialSetup(TestConstants.ADMIN_USERNAME, TestConstants.ADMIN_PASSWORD);

        UserModel firstUser = profile(oidcLogin());
        UserModel secondUser = profile(oidcLogin());

        Assertions.assertEquals(firstUser.getId(), secondUser.getId());
        Assertions.assertEquals(1, getAllUsers().stream().filter(u -> OIDC_USER_NAME.equals(u.getName())).count());
    }

    @Test
    void loginRejectedWhenInitialSetupRequired() throws Exception {
        CookieFilter cookies = new CookieFilter();
        Assertions.assertEquals(HttpStatus.SC_UNAUTHORIZED, oidcLogin(cookies));
        assertNotLoggedIn(cookies);
    }

    @Test
    void loginRejectedWhenLocalUserWithSameNameExists() throws Exception {
        initialSetup(TestConstants.ADMIN_USERNAME, TestConstants.ADMIN_PASSWORD);
        registerUser(OIDC_USER_NAME, "MyPassword123!");

        CookieFilter cookies = new CookieFilter();
        Assertions.assertEquals(HttpStatus.SC_UNAUTHORIZED, oidcLogin(cookies));
        assertNotLoggedIn(cookies);

        // the local user has not been linked to the oidc identity
        Assertions.assertEquals(1, getAllUsers().stream().filter(u -> OIDC_USER_NAME.equals(u.getName())).count());
    }

    @Test
    void loginRejectedWhenUserDisabled() throws Exception {
        initialSetup(TestConstants.ADMIN_USERNAME, TestConstants.ADMIN_PASSWORD);

        CookieFilter existingSession = oidcLogin();
        saveUser(profile(existingSession), false, false);

        // the existing session is no longer valid
        assertNotLoggedIn(existingSession);

        // and a new login is rejected
        CookieFilter newSession = new CookieFilter();
        Assertions.assertEquals(HttpStatus.SC_UNAUTHORIZED, oidcLogin(newSession));
        assertNotLoggedIn(newSession);
    }

    @Test
    void loginDoesNotGrantAdminRoleWithoutDefaultAdminRole() throws Exception {
        initialSetup(TestConstants.ADMIN_USERNAME, TestConstants.ADMIN_PASSWORD);

        // the token has the "admin" role, but not the default "commafeed-admin" role
        CookieFilter cookies = oidcLogin();
        Assertions.assertFalse(profile(cookies).isAdmin());
        assertIsAdmin(cookies, false);
    }

    @Test
    void loginRevokesAdminRoleGrantedInCommaFeed() throws Exception {
        initialSetup(TestConstants.ADMIN_USERNAME, TestConstants.ADMIN_PASSWORD);

        saveUser(profile(oidcLogin()), true, true);

        CookieFilter cookies = oidcLogin();
        Assertions.assertFalse(profile(cookies).isAdmin());
        assertIsAdmin(cookies, false);
    }
}
