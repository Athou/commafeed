package com.commafeed.integration.servlet;

import com.commafeed.TestConstants;
import com.commafeed.frontend.model.UserModel;
import com.commafeed.frontend.model.request.AdminSaveUserRequest;
import com.commafeed.integration.BaseIT;

import io.quarkus.test.junit.QuarkusTestProfile;
import io.restassured.RestAssured;
import io.restassured.common.mapper.TypeRef;
import io.restassured.filter.cookie.CookieFilter;
import io.restassured.http.ContentType;

import jakarta.ws.rs.core.HttpHeaders;

import org.apache.hc.core5.http.HttpStatus;
import org.apache.hc.core5.net.URIBuilder;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Base class for tests using the wiremock oidc provider, see OidcWiremockTestResource */
abstract class BaseOidcIT extends BaseIT {

    /** name of the user returned by the wiremock oidc provider */
    protected static final String OIDC_USER_NAME = "alice";

    /**
     * Performs the oidc authorization code flow against the wiremock oidc provider.
     *
     * @return the http status returned by commafeed when the oidc provider redirects back with the authorization code
     */
    protected int oidcLogin(CookieFilter cookies) throws Exception {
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

    /** performs a successful oidc login and returns the session */
    protected CookieFilter oidcLogin() throws Exception {
        CookieFilter cookies = new CookieFilter();
        int status = oidcLogin(cookies);
        if (status != HttpStatus.SC_MOVED_TEMPORARILY) {
            throw new AssertionError("oidc login failed with status " + status);
        }
        return cookies;
    }

    protected UserModel profile(CookieFilter cookies) {
        return RestAssured.given()
                .filter(cookies)
                .get("rest/user/profile")
                .then()
                .statusCode(HttpStatus.SC_OK)
                .extract()
                .as(UserModel.class);
    }

    protected void assertNotLoggedIn(CookieFilter cookies) {
        RestAssured.given().filter(cookies).get("rest/user/profile").then().statusCode(HttpStatus.SC_UNAUTHORIZED);
    }

    protected void assertIsAdmin(CookieFilter cookies, boolean admin) {
        RestAssured.given()
                .filter(cookies)
                .get("rest/admin/user/getAll")
                .then()
                .statusCode(admin ? HttpStatus.SC_OK : HttpStatus.SC_FORBIDDEN);
    }

    protected List<UserModel> getAllUsers() {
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

    /** updates the given user as the initial admin user */
    protected void saveUser(UserModel user, boolean enabled, boolean admin) {
        AdminSaveUserRequest req = new AdminSaveUserRequest();
        req.setId(user.getId());
        req.setName(user.getName());
        req.setEnabled(enabled);
        req.setAdmin(admin);
        RestAssured.given()
                .auth()
                .preemptive()
                .basic(TestConstants.ADMIN_USERNAME, TestConstants.ADMIN_PASSWORD)
                .body(req)
                .contentType(ContentType.JSON)
                .post("rest/admin/user/save")
                .then()
                .statusCode(HttpStatus.SC_OK);
    }

    public static class OidcProfile implements QuarkusTestProfile {
        @Override
        public Map<String, String> getConfigOverrides() {
            Map<String, String> overrides = new HashMap<>();
            overrides.put("quarkus.oidc.tenant-enabled", "true");
            overrides.put("quarkus.oidc.auth-server-url", "${keycloak.url}/realms/quarkus");
            overrides.put("quarkus.oidc.client-id", "commafeed");
            overrides.put("quarkus.oidc.credentials.secret", "secret");
            overrides.putAll(additionalConfigOverrides());
            return overrides;
        }

        protected Map<String, String> additionalConfigOverrides() {
            return Map.of();
        }
    }
}
