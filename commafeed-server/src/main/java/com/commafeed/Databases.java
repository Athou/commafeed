package com.commafeed;

import lombok.experimental.UtilityClass;

import java.util.List;

/**
 * Names of the supported databases. Each one has its own datasource, persistence unit and liquibase configuration with
 * the same name in application.properties.
 */
@UtilityClass
public final class Databases {

    public static final String H2 = "h2";
    public static final String POSTGRESQL = "postgresql";
    public static final String MYSQL = "mysql";
    public static final String MARIADB = "mariadb";

    /** Databases that are used instead of the embedded H2 database when their url is set */
    public static final List<String> EXTERNAL = List.of(POSTGRESQL, MYSQL, MARIADB);
}
