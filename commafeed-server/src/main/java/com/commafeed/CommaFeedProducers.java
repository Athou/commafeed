package com.commafeed;

import com.codahale.metrics.MetricRegistry;

import io.quarkus.arc.InjectableInstance;
import io.quarkus.hibernate.orm.PersistenceUnit;

import jakarta.enterprise.inject.Produces;
import jakarta.inject.Singleton;
import jakarta.persistence.EntityManager;

import java.time.InstantSource;
import java.util.List;
import java.util.stream.Stream;

@Singleton
public class CommaFeedProducers {

    @Produces
    @Singleton
    public InstantSource instantSource() {
        return InstantSource.system();
    }

    @Produces
    @Singleton
    public MetricRegistry metricRegistry() {
        return new MetricRegistry();
    }

    /**
     * There is one persistence unit per supported database (see application.properties), only one of them is active at
     * runtime. Expose its entity manager as the default entity manager.
     */
    @Produces
    @Singleton
    public EntityManager entityManager(
            @PersistenceUnit(Databases.H2) InjectableInstance<EntityManager> h2,
            @PersistenceUnit(Databases.POSTGRESQL) InjectableInstance<EntityManager> postgresql,
            @PersistenceUnit(Databases.MYSQL) InjectableInstance<EntityManager> mysql,
            @PersistenceUnit(Databases.MARIADB) InjectableInstance<EntityManager> mariadb) {
        List<EntityManager> active =
                Stream.of(h2, postgresql, mysql, mariadb).flatMap(instance -> instance.listActive().stream()).toList();
        if (active.size() != 1) {
            throw new IllegalStateException(
                    "Exactly one database must be active, found %d. H2 is used by default, to use another database set quarkus.datasource.<database>.jdbc.url, where <database> is one of %s"
                            .formatted(active.size(), String.join(", ", Databases.EXTERNAL)));
        }
        return active.getFirst();
    }
}
