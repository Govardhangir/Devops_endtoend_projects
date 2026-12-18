# VProfile on AWS: ECS Fargate Deployment Progress

Region: ap-south-1 (Mumbai)

## Phase 7: Backing services
- VPC with public, application, data and monitoring subnets across three Availability Zones
- Amazon RDS for MySQL
- Amazon ElastiCache for Memcached
- Amazon MQ for RabbitMQ
- Amazon OpenSearch Service (VPC access, SigV4 authentication)
- Amazon EFS with an access point for persistent uploads
- NAT gateway and VPC endpoints
- Secrets Manager for credentials

## Phase 8: ECS Fargate deployment
- ECS cluster `vprofile-cluster` (Fargate)
- Task definition `vprofile-app` (1 vCPU, 2 GiB, EFS mounted, container health check)
- ECS service running one task in private application subnets
- Deployment circuit breaker with automatic rollback enabled

## Phase 9: Website deployment
- ACM certificate for the application domain, issued via DNS validation
- Application Load Balancer in public subnets, using a dedicated security group
- HTTP listener on port 80 redirects to HTTPS on port 443 with TLS 1.3 policy
- IP-type target group with HTTP health checks on port 8080
- Route 53 alias record pointing the domain to the load balancer
- Service `vprofile-app-svc-alb` attached to the target group; the earlier service was replaced without downtime
- Verified: HTTPS responses from `/` and `/login`, HTTP to HTTPS redirect, healthy target

## Pending
- Switch the application from the RabbitMQ admin user to a dedicated application user
- Remove the temporary secret-read policy from the ECS execution role
- Functional testing: login, search, uploads, database, cache and messaging
- WAF protection (optional, not yet approved)
