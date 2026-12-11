package com.commafeed;

import io.smallrye.config.ConfigSourceContext;
import io.smallrye.config.ConfigSourceFactory;
import io.smallrye.config.ConfigValue;
import io.smallrye.config.PropertiesConfigSource;

import org.apache.commons.lang3.StringUtils;
import org.eclipse.microprofile.config.spi.ConfigSource;
import org.kohsuke.MetaInfServices;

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
        // we do this check here to prevent the h2 database file from being created
        if (StringUtils.isNotBlank(value(context, "quarkus.datasource.jdbc.url"))) {
            throw new IllegalStateException(
                    "Legacy database configuration detected (quarkus.datasource.jdbc.url). See the 8.0.0 changelog entry for migration instructions.");
        }

        boolean disableH2 = false;
        Map<String, String> values = new HashMap<>();
        for (String database : Databases.EXTERNAL) {
            String prefix = "quarkus.datasource." + database;
            boolean active =
                    StringUtils.isNotBlank(value(context, prefix + ".jdbc.url"))
                            || Boolean.parseBoolean(value(context, prefix + ".active"));
            values.put(prefix + ".active", String.valueOf(active));
            disableH2 |= active;
        }
        values.put("quarkus.datasource." + Databases.H2 + ".active", String.valueOf(!disableH2));

        return List.of(new PropertiesConfigSource(values, getClass().getSimpleName(), ORDINAL));
    }

    private static String value(ConfigSourceContext context, String name) {
        ConfigValue value = context.getValue(name);
        if (value == null || value.getConfigSourceOrdinal() <= ORDINAL) {
            return null;
        }
        return value.getValue();
    }
}
