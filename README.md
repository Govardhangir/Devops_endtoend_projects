# VProfile

A server-rendered Java application for user registration, login, profile updates,
and image uploads, with administrator demonstrations of MySQL, Memcached,
RabbitMQ, and Elasticsearch.

## Run locally with Docker Compose

Use WSL Ubuntu from this project directory:

```sh
python3 docker/scripts/setup-secrets.py
docker compose up -d --build
docker compose ps
```

All Dockerfiles use multiple stages. Compose defaults to `linux/amd64` and
BuildKit supplies `TARGETPLATFORM`; the Java builder uses the native build
platform. To target ARM64, use an ARM host or configured emulation:

```sh
DOCKER_PLATFORM=linux/arm64 docker compose up -d --build
```

Open **http://localhost:8080** after the application becomes healthy.
Subsequent starts only need `docker compose up -d`. Rebuild after source changes.
No host Java, Maven, or database installation is needed for container builds.

The application runtime uses Tomcat with a JRE instead of a JDK. The Elasticsearch
setup job uses a small Alpine/curl stage, while the search server retains the
official Elasticsearch image. Compare sizes after rebuilding; image listings
can count shared layers, so their displayed sizes are not additive disk usage.

The setup script generates passwords without displaying them and preserves
existing secret files. Never commit or share `secrets/`. It replaces the old
passwords stored in application properties; an `.env` password file is no longer
used. On a shared machine, keep the project and secret directory private.

Register your own account. New users can only update their own profile.
To grant administrator access to an existing account:

```sh
sh docker/scripts/grant-admin.sh your_username
```

Sign out and sign in again after a role change. Administrators can list users,
index users in Elasticsearch, and publish a broker test message. There is no
default administrator or sample user password.

## Verified dependency baseline

Versions were checked against Maven Central and official image releases on
2026-12-10. The project uses Spring Boot's dependency BOM for alignment; it
continues to deploy a traditional Spring MVC WAR, not a Boot executable JAR.

| Component | Version |
|---|---|
| Java | 25 LTS |
| Spring dependency BOM | 4.2.0 |
| Spring Framework / Security | 7.1.0 / 7.2.0 |
| Hibernate ORM / Validator | 7.4.15.Final / 9.1.6.Final |
| Jackson / JUnit | 3.1.8 / 6.1.3 |
| Maven | 3.10.2 |
| Tomcat | 11.0.30 |
| MySQL | 9.7.4.1, LTS series |
| RabbitMQ | 4.4.0 |
| Memcached | 1.6.46 |
| Elasticsearch | 9.6.0 |
| Optional HTTPS proxy: Caddy | 2.11.9 |

Exact library versions are managed in `pom.xml`. Unsupported Elasticsearch
7 clients and the unmaintained cache library have been replaced by bounded
JDK protocol clients. JSP pages use native HTML forms and local CSS; obsolete
browser scripts are excluded from the WAR.

## Tests and diagnostics

The multi-stage Dockerfile runs `mvn verify` in a Maven builder, then copies
only the packaged application into the Tomcat runtime image.

```sh
python3 docker/scripts/smoke-test.py
docker compose logs --tail 100 app
docker compose exec app curl -fsS http://localhost:8080/health/ready
```

The smoke test creates a randomly named synthetic account, checks security and
all service integrations, and removes its account and uploaded file afterward.
Run it against a local/test environment, not a live production database.

Native builds require JDK 25 and Maven 3.10.2:
`mvn clean verify`. Runtime service passwords must be supplied through
`DB_PASSWORD_FILE`, `RABBITMQ_PASSWORD_FILE`, and
`ELASTICSEARCH_PASSWORD_FILE`, or their corresponding environment variables.
The standalone WAR needs the schema in `docker/mysql/schema.sql`.

See [DEPLOYMENT.md](DEPLOYMENT.md) for volumes, backups, upgrades, HTTPS, and
deployment limitations.
