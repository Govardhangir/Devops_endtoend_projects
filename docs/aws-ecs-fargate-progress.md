# VProfile on AWS: Deployment Progress (Phases 1-9)

Region: ap-south-1 (Mumbai)
Legend: [x] done and verified in AWS, [~] partly done, [ ] not done or not verified

## Phase 1: AWS account preparation
- [x] Monthly budget configured (VProfile-Monthly-Budget)
- [x] Region selected: ap-south-1
- [x] AWS CLI authentication verified with a dedicated admin profile
- [ ] Account type, credits and expiry recorded (not verified in CLI)
- [ ] Root MFA configured (not verified in CLI)
- [ ] Service quotas checked (not verified in CLI)
- [ ] Pricing Calculator estimate saved (not verified in CLI)

## Phase 2: Application cloud readiness
- [x] Application image built and pushed (vprofile-app:v1.0.2)
- [x] OpenSearch SigV4 authentication
- [x] Shared sessions, EFS-backed uploads and schema setup for the AWS environment
- [ ] Dockerfile and Maven dependency review documented
- [ ] Buildx setup documented
- [ ] TLS for managed dependencies documented

## Phase 3: VPC and networking
- [x] VPC vprofile-vpc (10.20.0.0/16)
- [x] Public, application, data and monitoring subnets in three Availability Zones
- [x] Internet gateway and route tables
- [x] Security groups: ALB, ECS, RDS, cache, MQ, search, EFS, monitoring
- [x] NAT gateway (available)
- [x] S3 gateway and interface VPC endpoints (available)

## Phase 4: IAM and security
- [x] ECS task execution role (vprofile-ecs-execution-role)
- [x] ECS task role (vprofile-ecs-task-role)
- [x] Secrets Manager secrets for MySQL, RabbitMQ and related credentials
- [~] Least privilege: a temporary secret-read policy is still attached to the execution role
- [~] Encryption keys: services use AWS-managed keys; no customer-managed KMS key created
- [ ] CloudTrail audit trail (no trail found in the account)

## Phase 5: ECR and application image
- [x] ECR repository vprofile-app with immutable tags
- [x] Scan on push enabled
- [x] Lifecycle policy: expire untagged after 1 day, keep latest 5 tagged images
- [x] linux/amd64 image pushed (v1.0.2)
- [ ] Image digest and scan results recorded

## Phase 6: Prepare expensive resources
- [x] RDS MySQL, Memcached, Amazon MQ, OpenSearch and EFS configurations prepared
- [x] Cost estimate reviewed before launch
- [x] Database initialization and backup settings prepared

## Phase 7: Backing services
- [x] RDS MySQL vprofile-mysql (available, encrypted at rest, Single-AZ)
- [x] ElastiCache Memcached vprofile-memcached (available)
- [x] Amazon MQ RabbitMQ vprofile-rabbitmq (running)
- [x] OpenSearch vprofile-opensearch (VPC access, SigV4)
- [x] EFS vprofile-efs with access point (available)
- [x] Database schema initialized and connectivity validated
- [ ] RDS Multi-AZ (Single-AZ today; decide whether to keep for cost reasons)

## Phase 8: ECS Fargate deployment
- [x] ECS cluster vprofile-cluster (Fargate)
- [x] Task definition vprofile-app:3 (1 vCPU, 2 GiB, EFS mount, container health check)
- [x] Service vprofile-app-svc-alb with 1 running task, healthy
- [x] Deployment circuit breaker with rollback enabled
- [~] Dedicated RabbitMQ application user not yet in use; the task still uses the admin user

## Phase 9: Website deployment
- [x] ACM certificate for vprofile.endtoenddevops.website (issued)
- [x] Application Load Balancer vprofile-alb (active, internet-facing)
- [x] Target group vprofile-tg (IP, port 8080, healthy)
- [x] HTTP port 80 redirects to HTTPS port 443 (301)
- [x] HTTPS listener with TLS 1.3 policy
- [x] Route 53 alias record for vprofile.endtoenddevops.website
- [x] Website verified over HTTPS: / and /login return 200
- [ ] WAF protection (optional, not approved yet)
- [ ] Functional tests: login, search, uploads, database, cache and messaging

## Pending
- Switch the application to the dedicated RabbitMQ user (vprofile_app) and remove the temporary secret-read policy
- Create the CloudTrail audit trail
- Record the image digest and scan results
- Complete the Phase 9 functional tests
- Decide on WAF and RDS Multi-AZ
