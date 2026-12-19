# CommaFeed

Official docker images for https://github.com/Athou/commafeed/

## Quickstart

Start CommaFeed with a H2 embedded database. The app will be accessible on http://localhost:8082/

### docker

```
docker network create --ipv6 commafeed
docker run --name commafeed --detach --publish 8082:8082 --restart unless-stopped --network commafeed --volume /path/to/commafeed/data:/commafeed/data --memory 256M athou/commafeed:latest
```

### docker-compose

```
services:
  commafeed:
    image: athou/commafeed:latest
    restart: unless-stopped
    volumes:
      - ./data:/commafeed/data
    deploy:
      resources:
        limits:
          memory: 256M
    ports:
      - 8082:8082

networks:
  default:
    enable_ipv6: true
```

## Advanced

While using the H2 embedded database is perfectly fine for small instances, you may want to have more control over the
database. Here's an example that uses PostgreSQL:

```
services:
  commafeed:
    image: athou/commafeed:latest
    restart: unless-stopped
    environment:
      - QUARKUS_DATASOURCE_POSTGRESQL_JDBC_URL=jdbc:postgresql://postgresql:5432/commafeed
      - QUARKUS_DATASOURCE_POSTGRESQL_USERNAME=commafeed
      - QUARKUS_DATASOURCE_POSTGRESQL_PASSWORD=commafeed
    deploy:
      resources:
        limits:
          memory: 256M
    ports:
      - 8082:8082

  postgresql:
    image: postgres:latest
    restart: unless-stopped
    environment:
      POSTGRES_USER: commafeed
      POSTGRES_PASSWORD: commafeed
      POSTGRES_DB: commafeed
    volumes:
      - ./data:/var/lib/postgresql

networks:
  default:
    enable_ipv6: true
```

CommaFeed also supports MySQL and MariaDB, replace `POSTGRESQL` with `MYSQL` or `MARIADB` in the environment variables
above and use the corresponding url:

- MySQL:
  `QUARKUS_DATASOURCE_MYSQL_JDBC_URL=jdbc:mysql://localhost/commafeed?autoReconnect=true&failOverReadOnly=false&maxReconnects=20&rewriteBatchedStatements=true&timezone=UTC`
- MariaDB:
  `QUARKUS_DATASOURCE_MARIADB_JDBC_URL=jdbc:mariadb://localhost/commafeed?autoReconnect=true&failOverReadOnly=false&maxReconnects=20&rewriteBatchedStatements=true&timezone=UTC`

### IPv6

Docker networks don't have IPv6 connectivity by default. The examples above enable it so that CommaFeed can fetch
feeds from servers that are reachable over IPv6. This requires Docker Engine 27 or later.

## Configuration

All [CommaFeed settings](https://athou.github.io/commafeed/documentation) are
optional and have sensible default values.

See the [README](https://github.com/Athou/commafeed/) on GitHub for more configuration information.

### Updates

When CommaFeed is up and running, you can subscribe to [this feed](https://github.com/Athou/commafeed/releases.atom) to be notified of new releases.

## Docker tags

Tags are of the form `<version>[-jvm]` where:

- `<version>` is either:
    - a specific CommaFeed version (e.g. `5.0.0`)
    - `latest` (always points to the latest version)
    - `master` (always points to the latest git commit)
- `-jvm` is optional and indicates that CommaFeed is running on a JVM, and not compiled natively.
