package com.commafeed.integration.servlet;

import com.commafeed.TestConstants;
import com.commafeed.frontend.model.ServerInfo;
import com.commafeed.frontend.model.UserModel;
import com.commafeed.frontend.model.request.AdminSaveUserRequest;
import com.commafeed.integration.BaseIT;

import io.quarkus.test.common.WithTestResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import io.quarkus.test.oidc.server.OidcWiremockTestResource;
import io.restassured.RestAssured;
import io.restassured.common.mapper.TypeRef;
import io.restassured.filter.cookie.CookieFilter;
import io.restassured.http.ContentType;

import jakarta.ws.rs.core.HttpHeaders;

import org.apache.hc.core5.http.HttpStatus;
import org.apache.hc.core5.net.URIBuilder;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

@QuarkusTest
@TestProfile(OidcLoginIT.OidcProfile.class)
@WithTestResource(OidcWiremockTestResource.class)
class OidcLoginIT extends BaseIT {

    /** name of the user returned by the wiremock oidc provider */
    private static final String OIDC_USER_NAME = "alice";

    @Test
    void oidcEnabledInServerInfo() {
        ServerInfo info =
                RestAssured.given()
                        .get("rest/server/get")
                        .then()
                        .statusCode(HttpStatus.SC_OK)
                        .extract()
                        .as(ServerInfo.class);
        Assertions.assertTrue(info.isOidcEnabled());
    }

    @Test
    void loginCreatesUser() throws Exception {
        initialSetup(TestConstants.ADMIN_USERNAME, TestConstants.ADMIN_PASSWORD);

        CookieFilter cookies = new CookieFilter();
        Assertions.assertEquals(HttpStatus.SC_MOVED_TEMPORARILY, oidcLogin(cookies));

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
    void loginTwiceReusesUser() throws Exception {
        initialSetup(TestConstants.ADMIN_USERNAME, TestConstants.ADMIN_PASSWORD);

        CookieFilter firstSession = new CookieFilter();
        Assertions.assertEquals(HttpStatus.SC_MOVED_TEMPORARILY, oidcLogin(firstSession));
        UserModel firstUser = profile(firstSession);

        CookieFilter secondSession = new CookieFilter();
        Assertions.assertEquals(HttpStatus.SC_MOVED_TEMPORARILY, oidcLogin(secondSession));
        UserModel secondUser = profile(secondSession);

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

        CookieFilter existingSession = new CookieFilter();
        Assertions.assertEquals(HttpStatus.SC_MOVED_TEMPORARILY, oidcLogin(existingSession));
        UserModel user = profile(existingSession);

        AdminSaveUserRequest req = new AdminSaveUserRequest();
        req.setId(user.getId());
        req.setName(user.getName());
        req.setEnabled(false);
        req.setAdmin(false);
        RestAssured.given()
                .auth()
                .preemptive()
                .basic(TestConstants.ADMIN_USERNAME, TestConstants.ADMIN_PASSWORD)
                .body(req)
                .contentType(ContentType.JSON)
                .post("rest/admin/user/save")
                .then()
                .statusCode(HttpStatus.SC_OK);

        // the existing session is no longer valid
        assertNotLoggedIn(existingSession);

        // and a new login is rejected
        CookieFilter newSession = new CookieFilter();
        Assertions.assertEquals(HttpStatus.SC_UNAUTHORIZED, oidcLogin(newSession));
        assertNotLoggedIn(newSession);
    }

    /**
     * Performs the oidc authorization code flow against the wiremock oidc provider.
     *
     * @return the http status returned by commafeed when the oidc provider redirects back with the authorization code
     */
    private int oidcLogin(CookieFilter cookies) throws Exception {
        // commafeed redirects to the oidc provider login page
        String loginPage =
                RestAssured.given()
                        .filter(cookies)
                        .redirects()
                        .follow(false)
                        .get("oidc/login")
                        .then()
                        .statusCode(HttpStatus.SC_MOVED_TEMPORARILY)
                        .extract()
                        .header(HttpHeaders.LOCATION);

        // submit the login form, the oidc provider redirects back to commafeed with an authorization code
        String callback =
                RestAssured.given()
                        .redirects()
                        .follow(false)
                        .urlEncodingEnabled(false)
                        .get(new URIBuilder(loginPage).setPath("/login").build())
                        .then()
                        .statusCode(HttpStatus.SC_MOVED_TEMPORARILY)
                        .extract()
                        .header(HttpHeaders.LOCATION);

        // commafeed exchanges the code for tokens and creates a session
        return RestAssured.given()
                .filter(cookies)
                .redirects()
                .follow(false)
                .urlEncodingEnabled(false)
                .get(callback)
                .then()
                .extract()
                .statusCode();
    }

    private UserModel profile(CookieFilter cookies) {
        return RestAssured.given()
                .filter(cookies)
                .get("rest/user/profile")
                .then()
                .statusCode(HttpStatus.SC_OK)
                .extract()
                .as(UserModel.class);
    }

    private void assertNotLoggedIn(CookieFilter cookies) {
        RestAssured.given().filter(cookies).get("rest/user/profile").then().statusCode(HttpStatus.SC_UNAUTHORIZED);
    }

    private List<UserModel> getAllUsers() {
        return RestAssured.given()
                .auth()
                .preemptive()
                .basic(TestConstants.ADMIN_USERNAME, TestConstants.ADMIN_PASSWORD)
                .get("rest/admin/user/getAll")
                .then()
                .statusCode(HttpStatus.SC_OK)
                .extract()
                .as(new TypeRef<>() {});
    }

    public static class OidcProfile implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            return Map.of(
                    "quarkus.oidc.tenant-enabled", "true",
                    "quarkus.oidc.auth-server-url", "${keycloak.url}/realms/quarkus",
                    "quarkus.oidc.client-id", "commafeed",
                    "quarkus.oidc.credentials.secret", "secret");
        }
    }
}
