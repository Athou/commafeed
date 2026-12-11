package com.commafeed;

import io.smallrye.config.PropertiesConfigSource;
import io.smallrye.config.SmallRyeConfig;
import io.smallrye.config.SmallRyeConfigBuilder;

import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.Map;

class DatabaseActivationConfigSourceFactoryTest {

    @Test
    void h2IsActiveByDefault() {
        SmallRyeConfig config = build(Map.of());
        assertActive(config, "h2");
    }

    @Test
    void databaseIsActiveWhenUrlIsSet() {
        SmallRyeConfig config =
                build(Map.of("quarkus.datasource.postgresql.jdbc.url", "jdbc:postgresql://localhost/commafeed"));
        assertActive(config, "postgresql");
    }

    @Test
    void databaseIsActiveWhenExplicitlyActivated() {
        SmallRyeConfig config = build(Map.of("quarkus.datasource.mariadb.active", "true"));
        assertActive(config, "mariadb");
    }

    @Test
    void legacyConfigurationIsRejected() {
        Map<String, String> properties = Map.of("quarkus.datasource.jdbc.url", "jdbc:postgresql://localhost/commafeed");
        Exception e = Assertions.assertThrows(Exception.class, () -> build(properties));
        Assertions.assertTrue(
                rootCauseMessage(e).contains("Legacy database configuration detected"), rootCauseMessage(e));
    }

    @Test
    void multipleDatabasesAreRejected() {
        Map<String, String> properties =
                Map.of(
                        "quarkus.datasource.postgresql.jdbc.url",
                        "jdbc:postgresql://localhost/commafeed",
                        "quarkus.datasource.mysql.jdbc.url",
                        "jdbc:mysql://localhost/commafeed");
        Exception e = Assertions.assertThrows(Exception.class, () -> build(properties));
        Assertions.assertTrue(rootCauseMessage(e).contains("Multiple databases configured"), rootCauseMessage(e));
    }

    private static SmallRyeConfig build(Map<String, String> properties) {
        return new SmallRyeConfigBuilder()
                .withSources(new PropertiesConfigSource(properties, "test", 300))
                .withSources(new DatabaseActivationConfigSourceFactory())
                .build();
    }

    private static void assertActive(SmallRyeConfig config, String expected) {
        for (String database : new String[] {"h2", "postgresql", "mysql", "mariadb"}) {
            Assertions.assertEquals(
                    database.equals(expected),
                    config.getValue("quarkus.datasource." + database + ".active", Boolean.class),
                    database);
        }
    }

    private static String rootCauseMessage(Throwable t) {
        while (t.getCause() != null) {
            t = t.getCause();
        }
        return t.getMessage();
    }
}
