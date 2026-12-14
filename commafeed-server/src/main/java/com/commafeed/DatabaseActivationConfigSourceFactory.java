package com.commafeed;

import io.smallrye.config.ConfigSourceContext;
import io.smallrye.config.ConfigSourceFactory;
import io.smallrye.config.ConfigValue;
import io.smallrye.config.PropertiesConfigSource;

import org.apache.commons.lang3.StringUtils;
import org.eclipse.microprofile.config.spi.ConfigSource;
import org.kohsuke.MetaInfServices;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Activates every database whose url is set or that is explicitly marked as active (e.g. in tests, where the url comes
 * from dev services).
 */
@MetaInfServices
public class DatabaseActivationConfigSourceFactory implements ConfigSourceFactory {

    private static final int ORDINAL = 50;

    @Override
    public Iterable<ConfigSource> getConfigSources(ConfigSourceContext context) {

        List<String> activeDatabases = new ArrayList<>();
        Map<String, String> values = new HashMap<>();
        for (String database : Databases.EXTERNAL) {
            String prefix = "quarkus.datasource." + database;
            boolean active =
                    StringUtils.isNotBlank(value(context, prefix + ".jdbc.url"))
                            || Boolean.parseBoolean(value(context, prefix + ".active"));
            values.put(prefix + ".active", String.valueOf(active));
            if (active) {
                activeDatabases.add(database);
            }
        }
        values.put("quarkus.datasource.%s.active".formatted(Databases.H2), String.valueOf(activeDatabases.isEmpty()));

        // we do those checks here because it's really early in the quarkus lifecycle and it will prevent the h2
        // database files from being created on disk if h2 is not active
        checkNoLegacyConfiguration(context);
        checkAtMostOneDatabase(activeDatabases);

        return List.of(new PropertiesConfigSource(values, getClass().getSimpleName(), ORDINAL));
    }

    private static void checkNoLegacyConfiguration(ConfigSourceContext context) {
        if (StringUtils.isNotBlank(value(context, "quarkus.datasource.jdbc.url"))) {
            throw new IllegalStateException(
                    "Legacy database configuration detected (quarkus.datasource.jdbc.url). See the 8.0.0 changelog entry for migration instructions.");
        }
    }

    private static void checkAtMostOneDatabase(List<String> activeDatabases) {
        if (activeDatabases.size() > 1) {
            throw new IllegalStateException(
                    "Multiple databases configured (%s), only one database can be used at a time. Set quarkus.datasource.<database>.jdbc.url for only one of them."
                            .formatted(String.join(", ", activeDatabases)));
        }
    }

    private static String value(ConfigSourceContext context, String name) {
        ConfigValue value = context.getValue(name);
        if (value == null || value.getConfigSourceOrdinal() <= ORDINAL) {
            return null;
        }
        return value.getValue();
    }
}
