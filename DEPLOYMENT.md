# Deployment and operations

## Local topology

Compose starts the WAR on Tomcat, MySQL, RabbitMQ, Memcached, Elasticsearch, and
a short-lived Elasticsearch account setup job. Each service has a separate
Dockerfile under `docker/`. The Java Dockerfile uses separate Maven build and Tomcat runtime stages.

Only the application is published, on host loopback port 8080. The backing
services share an internal Docker network and have no host ports. The application
also has a frontend network so Docker can publish its loopback port. Passwords
are supplied as Compose secret files, not literal image or Compose environment
values. The app's Elasticsearch account is limited to the `users` index.

Elasticsearch authentication is enabled. HTTP between services on the isolated
single-host network is not encrypted; deploy managed TLS-enabled services or
add service TLS before extending this network across hosts or security boundaries.
Compose secret files are ordinary host files, not an encrypted secret vault.

## Host requirements

Use Docker Engine with BuildKit and Docker Compose v2. Budget at least 8 GiB
of host RAM, preferably more for builds, and adequate free disk space for images
and persistent data. Current memory limits are starting values for local use,
not production capacity measurements. On a production Linux host, configure
Elasticsearch's host settings (including `vm.max_map_count`) according to its
version's official Docker installation guide.

Readiness checks validate the database schema, broker listener, cache response,
Elasticsearch health, and application database connectivity. The application
readiness endpoint intentionally checks MySQL; cache/search/broker outages affect
their features separately. A Docker health check reports health; Docker Compose
does not automatically restart a running container just because it is unhealthy.
Set up monitoring and alerts for a public deployment.

## Persistence and upgrades

Named volumes store MySQL data, RabbitMQ data, Elasticsearch data, and uploads.
RabbitMQ has a fixed hostname/node identity. Memcached is disposable.

The updated major versions use new `*_v2` data volumes. Existing old-version
volumes are retained and are not automatically migrated. Do not mount MySQL 8
or Elasticsearch 7 data directories directly into these new major versions.
For existing data, back up and rehearse the vendor-supported upgrade path or
restore a reviewed logical database export into a test instance first. Update
IDs to BIGINT, enforce unique non-null usernames, and seed ROLE_ADMIN before
enabling the new schema validation. Resolve duplicate usernames before adding
the constraint. The old SQL dumps are reference material and may contain sample
account data; they are neither imported nor shipped in the WAR.

The initialization SQL executes only when a new MySQL volume is empty. Editing
it later does not update an existing database. Maintain reviewed migrations for
subsequent schema changes.

Do not delete secret files after initializing a volume. Changing a file does
not rotate an existing MySQL or RabbitMQ account automatically; update the
service's account and its secret together. Protect secret backups separately.

## Backups

```sh
sh docker/scripts/backup.sh
```

This writes a logical MySQL dump and uploaded files under ignored `.backups/`.
Copy backups to encrypted off-host storage, define retention, and rehearse
restores. The two files are not an atomic cross-service snapshot; pause writes
for a consistent production backup. Search documents can be rebuilt from MySQL
using the admin indexing action. Broker disaster recovery needs a separate
procedure if messages become business-critical.

To restore, stop application writes, restore the reviewed SQL dump into the
correct MySQL database with appropriate credentials, restore uploads to the
uploads volume, start the app, and rebuild the search index. Verify account and
upload access before resuming traffic. Never use `docker compose down -v` unless
you intentionally want to delete the stack's persistent data.

## HTTPS later

Local HTTP remains enabled as requested. For a public server, point your domain
to it and allow inbound ports 80 and 443, then run:

```sh
export PUBLIC_HOST=your-real-domain.example
docker compose -f compose.yaml -f compose.production.yaml up -d --build
```

The optional Caddy service obtains and renews certificates and forwards HTTPS
requests to Tomcat. Its persistent volumes store certificate state. Tomcat
recognizes forwarded HTTPS and can issue secure session cookies. The optional
proxy was configuration-tested; public DNS, certificate issuance, and public
network access must be verified on the real server.

## Production boundaries

This is a tested single-host deployment baseline. It does not provide host
failover, a replicated database, a RabbitMQ cluster, or a multi-node search
cluster. A host failure still interrupts all services. Arrange managed services
or replication if your availability requirements demand it.

Before a public launch, perform workload and vulnerability testing, verify the
backup/restore and secret-rotation procedures, configure host patching and access
controls, and provide monitoring. Pin image digests in your release process and
review newer security patches regularly; fixed version numbers are not a promise
of indefinite support.

The broker consumer currently demonstrates receipt and acknowledgement. It
does not implement a business transaction, an outbox, or exactly-once processing.
