package com.commafeed.integration.rest;

import com.commafeed.TestConstants;
import com.commafeed.frontend.model.PrivateServerInfo;
import com.commafeed.frontend.model.PublicServerInfo;
import com.commafeed.integration.BaseIT;

import io.quarkus.test.junit.QuarkusTest;
import io.restassured.RestAssured;

import org.apache.hc.core5.http.HttpStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

@QuarkusTest
class ServerIT extends BaseIT {

    @AfterEach
    void tearDown() {
        RestAssured.reset();
    }

    @Test
    void getPublicServerInfos() {
        PublicServerInfo serverInfos =
                RestAssured.given()
                        .get("rest/server/get")
                        .then()
                        .statusCode(HttpStatus.SC_OK)
                        .extract()
                        .as(PublicServerInfo.class);
        Assertions.assertTrue(serverInfos.isAllowRegistrations());
        Assertions.assertTrue(serverInfos.isSmtpEnabled());
        Assertions.assertTrue(serverInfos.isDemoAccountEnabled());
        Assertions.assertEquals(4, serverInfos.getMinimumPasswordLength());
    }

    @Test
    void getPrivateServerInfosRequiresAuthentication() {
        RestAssured.given().get("rest/server/getPrivate").then().statusCode(HttpStatus.SC_UNAUTHORIZED);
    }

    @Test
    void getPrivateServerInfos() {
        initialSetup(TestConstants.ADMIN_USERNAME, TestConstants.ADMIN_PASSWORD);
        authenticateAs(TestConstants.ADMIN_USERNAME, TestConstants.ADMIN_PASSWORD);

        PrivateServerInfo serverInfos =
                RestAssured.given()
                        .get("rest/server/getPrivate")
                        .then()
                        .statusCode(HttpStatus.SC_OK)
                        .extract()
                        .as(PrivateServerInfo.class);
        Assertions.assertNotNull(serverInfos.getVersion());
        Assertions.assertNotNull(serverInfos.getGitCommit());
        Assertions.assertTrue(serverInfos.isWebsocketEnabled());
        Assertions.assertEquals(900000, serverInfos.getWebsocketPingInterval());
        Assertions.assertEquals(30000, serverInfos.getTreeReloadInterval());
        Assertions.assertEquals(60000, serverInfos.getForceRefreshCooldownDuration());
        Assertions.assertTrue(serverInfos.isPushNotificationsEnabled());
    }
}
