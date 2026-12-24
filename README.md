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

## Phase 2.03: Terraform and Ansible project structure

This section explains the infrastructure folders created in roadmap step 2.03. No AWS resources were created. Do not run `terraform apply` or `terraform destroy` for this phase.

### What each folder is for

| Path | Purpose |
|---|---|
| `infrastructure/terraform/bootstrap/` | Root for shared setup that later creates the remote state bucket (2.04). |
| `infrastructure/terraform/environments/<env>/<layer>/` | One Terraform root per environment and layer. `<env>` is `learning` or `production`; `<layer>` is `core`, `data` or `application`. |
| `infrastructure/terraform/modules/` | Reusable building blocks, one folder per AWS service. Modules hold no state and do not configure providers. |
| `infrastructure/ansible/` | Server configuration. `requirements.yml` pins the Ansible AWS collections. |
| `infrastructure/docs/`, `infrastructure/scripts/` | Reserved for documentation and helper scripts. |

Each root is a separate Terraform state boundary. A change in `data` cannot recreate `application` resources, and learning state never touches production state.

### Guardrails

- `versions.tf` requires Terraform 1.17 or later and AWS provider 6.x.
- `provider.tf` sets `region = "ap-south-1"` and `allowed_account_ids = ["700628226144"]`, so Terraform refuses to act in any other account.
- `default_tags` adds `Project`, `Environment`, `Owner` and `ManagedBy` to every resource.
- `.terraform.lock.hcl` records the exact provider version (6.75.0) and checksums. It is committed; the rest of `.terraform/` is ignored.
- `.gitignore` excludes state, `*.tfvars`, `backend.hcl`, saved plans, `secrets/`, keys and logs.

### Check the setup

```sh
cd infrastructure/terraform/environments/learning/core
terraform fmt -check -recursive ../../../..
terraform init -backend=false
terraform validate
```

`validate` checks configuration consistency only. It does not contact AWS resources.

### Status

- Validated: all seven roots pass `terraform validate`, and `terraform fmt -check` is clean.
- Done in 2.04: remote state bucket, versioning, encryption, locking and state for all roots (see the Phase 2.04 section).
- Production is prepared only and will not be deployed without approval.

## Phase 2.04: Terraform remote state

Terraform keeps a record of every resource it manages in a state file. Losing or corrupting that file means Terraform can no longer see what it built. Two people or processes writing the same file at once can corrupt it too. Remote state fixes both: the file lives in a private S3 bucket with versioning, and Terraform takes a lock before it writes.

### What was created (account 700628226144, ap-south-1)

Created by `infrastructure/terraform/bootstrap/state.tf`, which was reviewed as a plan before apply:

| Resource | Setting | Why |
|---|---|---|
| S3 bucket `vprofile-tfstate-700628226144-ap-south-1` | Private, `prevent_destroy` | One bucket for every root. The account ID in the name keeps it unique. |
| Versioning | Enabled | Each state write keeps the previous version, so a bad write can be reverted. |
| Encryption | SSE-S3 (AES256) | Encrypted at rest. SSE-S3 avoids the monthly charge of a KMS key. |
| Public access block | All four settings on | State can never be made public. |
| Bucket owner enforced | Yes | Disables legacy ACLs. |
| Bucket policy | Denies requests not over TLS | State is only read or written over HTTPS. |
| Lifecycle rule | Old versions expire after 90 days | Keeps recovery history without unbounded storage. |
| IAM policy `vprofile-terraform-state-access` | Read/write on `learning/*` and `production/*`; delete only on `*.tflock` files | Least-privilege access for backend use. Created but not attached to any user yet (see the open items below). |

### How locking works

Native S3 locking (`use_lockfile = true`, Terraform 1.10 and later) creates a `<state-key>.tflock` object while Terraform runs. A second run that finds the lock stops with "Error acquiring the state lock". No DynamoDB table is needed.

### State keys

Each Terraform root has its own state key, so a change in one layer cannot affect another:

| Root | State key |
|---|---|
| learning core, data, application | `learning/core/`, `learning/data/`, `learning/application/` |
| production core, data, application | `production/core/`, `production/data/`, `production/application/` |

Each root has a `backend.tf` (an empty S3 backend block, committed) and a `backend.hcl` (the bucket, key, region and allowed account, git-ignored). `backend.hcl.example` is a sanitized template for each root. Initialize a root like this:

```sh
cd infrastructure/terraform/environments/learning/core
terraform init -reconfigure -backend-config=backend.hcl
```

### The bootstrap root's state is in S3

The bootstrap root first kept its state in a local file, because it creates the bucket. That state was then migrated into the same bucket under `bootstrap/terraform.tfstate`, so it has versioning and encryption too. A plan after the migration showed no changes. The local copy was deleted, and a backup from before the migration is kept outside the project.

### Verification

- Bucket region `ap-south-1`, versioning `Enabled`, encryption `AES256`, all four public-access blocks `true`, ownership `BucketOwnerEnforced`, lifecycle rule `Enabled` (90 days). Each was checked with the AWS CLI.
- All six state objects exist in the bucket. Each root was initialized with its backend and given an empty apply, which creates only its state object.
- Locking: a temporary lock object was placed on `learning/core`. A plan failed with "Error acquiring the state lock". The lock was then removed. No locks remain active. Their old versions are noncurrent and expire after 90 days.
- Recovery: tested on `learning/core`. A temporary output created a second state version. The first version was then restored, and the output disappeared, which confirms the restore works.
- No compute, database or networking resources were created in this phase.

### Cost

The state files are a few kilobytes each. Mumbai S3 Standard storage is about $0.025 per GB-month, so the cost is effectively zero. The account is on the free plan with credit remaining.

### Next

2.05 creates the networking module (VPC, subnets and routing), which is the first real AWS resource set.

### Audit findings and what was changed

An independent audit of this phase found the following. Each finding was checked against the live account and the files.

| Finding | Result | Action |
|---|---|---|
| Policy paths did not match state keys (`vprofile/*` instead of `learning/*` and `production/*`) | Confirmed | Corrected. The IAM simulator confirmed state and lock access under the real paths, and denied the old path. |
| Policy allowed deleting state objects | Confirmed. HashiCorp requires delete only for the lock file. | Delete now applies only to `*.tflock` files. |
| Policy not attached; Terraform runs as `vprofile-admin` with AdministratorAccess | Confirmed | Fixed in part. Two deployer roles were created and tested (see Deployer roles). Terraform still runs as the admin; switching providers to the roles is the next step. |
| Bootstrap state existed only on this machine | Confirmed | Fixed. Migrated to S3 under `bootstrap/terraform.tfstate`. |
| No recovery test | Confirmed | Fixed. Restore tested on `learning/core` (see Verification). |
| Backend had no account guardrail | Confirmed | Fixed. `allowed_account_ids` added to every backend config. |
| No `backend.hcl.example` templates | Confirmed | Fixed. Added to all roots. |
| Terraform not on the MCP shell's PATH | Confirmed | Terraform lives in `~/.local/bin`. Add that folder to PATH in the shell that runs the audit. |

### Deployer roles

Two IAM roles, one per environment, were created by `infrastructure/terraform/bootstrap/iam_deployers.tf`:

| Role | Can do | Cannot do |
|---|---|---|
| `vprofile-tf-learning` | List and read/write `learning/*` state and lock files. Delete only `learning/*.tflock`. | Read production state. Delete state files. |
| `vprofile-tf-production` | The same, for `production/*`. | Read learning state. Delete state files. |

Both roles trust only `vprofile-admin` to assume them, for up to one hour. No access keys were created, so no long-lived secrets exist.

How they were tested:
- The learning role ran `terraform init` and `terraform plan` on `learning/core` and reported no changes.
- The production role ran `terraform init` and `terraform plan` on `production/core` and reported no changes.
- Each role read its own state and was refused on the other environment's state.
- The IAM simulator confirmed that neither role can delete state files, and that each role's lock-file deletion is allowed.

Limits:
- The roles can manage state only. They have no permission to create AWS resources yet. Each later phase adds the permissions it needs.
- The Terraform providers still run as the admin. To use the roles, each environment's provider needs an `assume_role` block. That change comes with the first resource phase (2.05).

## Approval record

| Date | Approved by | What |
|---|---|---|
| 2026-12-23 | Project owner, in chat | Create the S3 state bucket and the backend IAM policy (2.04.02). Cost estimate: effectively zero, see the 2.04 section. |
| 2026-12-23 | Project owner, in chat | Create per-environment deployer roles `vprofile-tf-learning` and `vprofile-tf-production`, state access only (2.04.11). |
| 2026-12-23 | Requested in the 2.05 task; not separately approved in chat | Switch the environment providers to the deployer roles (2.05.00). Add a read-only `ec2:Describe*` grant in `ap-south-1` so plans can refresh network resources. Needs explicit approval before 2.16. |

## Phase 2.05: Networking module

Planned, validated and not applied. Apply belongs to 2.16, after approval. No AWS resources were created in this phase.

### Layout

Each environment has its own VPC, so learning and production never overlap:

| Environment | VPC CIDR |
|---|---|
| learning | `10.10.0.0/16` |
| production | `10.20.0.0/16` |

Each VPC has 12 subnets of /24, in four tiers across three AZs (`ap-south-1a`, `b`, `c`). The third octet sets the tier: public `0-2`, application `10-12`, data `20-22`, monitoring `30-32`.

| Tier | Route table | Purpose |
|---|---|---|
| Public | Default route to the Internet Gateway | Load balancer (2.10). Nothing else runs here. |
| Application | Private, no default route | ECS Fargate tasks (2.09). |
| Data | Private, no default route | RDS, ElastiCache, Amazon MQ, OpenSearch, EFS. |
| Monitoring | Private, no default route | Monitoring EC2 (2.11). Reached through Systems Manager, not open ports. |

DNS support and DNS hostnames are on. The VPC's default security group is emptied, so it allows nothing. Subnets do not auto-assign public IPs.

### Security groups

Rules reference other groups by ID, not by IP range, so they follow the workload.

| Group | Inbound | Outbound |
|---|---|---|
| `alb` | 80 and 443 from anywhere | Application port to `app` |
| `app` | Application port from `alb` and `monitoring` | 3306 to `rds`, 11211 to `memcached`, 5671 to `mq`, 443 to `opensearch`, 2049 to `efs`, 443 to anywhere (narrow it once endpoints or NAT are approved) |
| `rds` | 3306 from `app` | None |
| `memcached` | 11211 from `app` | None |
| `mq` | 5671 from `app` | None |
| `opensearch` | 443 from `app` | None |
| `efs` | 2049 from `app` | None |
| `monitoring` | None | Application port to `app`, 443 to anywhere |

### Plan results

Both core roots were initialized with the deployer roles and planned, with no apply:

- learning: 58 to add, 0 to change, 0 to destroy
- production: 58 to add, 0 to change, 0 to destroy
- Created in each: 1 VPC, 1 default security group (locked down), 1 Internet Gateway, 12 subnets, 4 route tables, 1 default route, 12 route-table associations, 8 security groups and 18 security-group rules.
- The plan contains no NAT Gateway, Elastic IP, VPC endpoint, load balancer or EC2 instance.

### Deliberately not created

| Item | Why | When |
|---|---|---|
| NAT Gateway | Billed per hour plus data processed. Private subnets have no internet route until it is approved. | Plan in 2.05.09, approve in 2.16.07 |
| Interface VPC endpoints | Billed per hour per AZ. Needed for private access to ECR, Secrets Manager, CloudWatch Logs, Systems Manager and STS. | Plan in 2.05.09, approve in 2.16.07 |
| S3 gateway endpoint | No hourly charge, and ECR image layers need it. Add it with the endpoint decision. | 2.16.07 |
| VPC flow logs | Log ingestion is billed. Decide with the audit requirements. | 2.06.08 |

Private-only access needs these endpoints: ECR (`api` and `dkr`), S3 (gateway), CloudWatch Logs, Secrets Manager, Systems Manager (`ssm`, `ssmmessages`, `ec2messages`) and STS. Without them, or NAT, the private tasks and the monitoring host cannot reach AWS services.

### Permissions

The deployer roles can describe EC2 resources in `ap-south-1`, which is enough for plan. They cannot create networking resources yet. The reviewed apply in 2.16 adds those permissions, with approval.

### Naming note

Core-layer names include the layer, for example `vprofile-learning-core-public-a`. This keeps names unique across layers.

### Next

2.06 builds IAM and security. Before 2.16 applies anything, the deployer roles need create permissions scoped to the networking resources.
