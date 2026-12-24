# One security group per tier or service. Rules reference other groups by ID, not by CIDR,
# so access follows the workload rather than IP addresses. Ports are fixed by the application.

locals {
  services = toset(["alb", "app", "rds", "memcached", "mq", "opensearch", "efs", "monitoring"])
}

resource "aws_security_group" "this" {
  for_each = local.services

  name        = "${var.name_prefix}-${each.key}-sg"
  description = "VProfile ${each.key} security group"
  vpc_id      = var.vpc_id

  tags = {
    Name = "${var.name_prefix}-${each.key}-sg"
  }
}

# Public entry point: HTTP and HTTPS from the internet, forwarded to the app only.
resource "aws_vpc_security_group_ingress_rule" "alb_http" {
  security_group_id = aws_security_group.this["alb"].id
  cidr_ipv4         = "0.0.0.0/0"
  from_port         = 80
  to_port           = 80
  ip_protocol       = "tcp"
}

resource "aws_vpc_security_group_ingress_rule" "alb_https" {
  security_group_id = aws_security_group.this["alb"].id
  cidr_ipv4         = "0.0.0.0/0"
  from_port         = 443
  to_port           = 443
  ip_protocol       = "tcp"
}

resource "aws_vpc_security_group_egress_rule" "alb_to_app" {
  security_group_id            = aws_security_group.this["alb"].id
  referenced_security_group_id = aws_security_group.this["app"].id
  from_port                    = var.app_port
  to_port                      = var.app_port
  ip_protocol                  = "tcp"
}

# Application tasks accept traffic from the load balancer and from the monitoring host (metrics scrape).
resource "aws_vpc_security_group_ingress_rule" "app_from_alb" {
  security_group_id            = aws_security_group.this["app"].id
  referenced_security_group_id = aws_security_group.this["alb"].id
  from_port                    = var.app_port
  to_port                      = var.app_port
  ip_protocol                  = "tcp"
}

resource "aws_vpc_security_group_ingress_rule" "app_from_monitoring" {
  security_group_id            = aws_security_group.this["app"].id
  referenced_security_group_id = aws_security_group.this["monitoring"].id
  from_port                    = var.app_port
  to_port                      = var.app_port
  ip_protocol                  = "tcp"
}

# App outbound: only the data services it uses, plus HTTPS to AWS APIs.
# HTTPS to 0.0.0.0/0 stays until VPC endpoints or NAT are approved, then it is narrowed.
locals {
  app_egress = {
    mysql      = { sg = "rds", port = 3306 }
    memcached  = { sg = "memcached", port = 11211 }
    mq         = { sg = "mq", port = 5671 }
    opensearch = { sg = "opensearch", port = 443 }
    efs        = { sg = "efs", port = 2049 }
  }
}

resource "aws_vpc_security_group_egress_rule" "app_to_service" {
  for_each = local.app_egress

  security_group_id            = aws_security_group.this["app"].id
  referenced_security_group_id = aws_security_group.this[each.value.sg].id
  from_port                    = each.value.port
  to_port                      = each.value.port
  ip_protocol                  = "tcp"
}

resource "aws_vpc_security_group_egress_rule" "app_https" {
  security_group_id = aws_security_group.this["app"].id
  cidr_ipv4         = "0.0.0.0/0"
  from_port         = 443
  to_port           = 443
  ip_protocol       = "tcp"
}

# Data services accept connections only from the application tasks.
resource "aws_vpc_security_group_ingress_rule" "rds_from_app" {
  security_group_id            = aws_security_group.this["rds"].id
  referenced_security_group_id = aws_security_group.this["app"].id
  from_port                    = 3306
  to_port                      = 3306
  ip_protocol                  = "tcp"
}

resource "aws_vpc_security_group_ingress_rule" "memcached_from_app" {
  security_group_id            = aws_security_group.this["memcached"].id
  referenced_security_group_id = aws_security_group.this["app"].id
  from_port                    = 11211
  to_port                      = 11211
  ip_protocol                  = "tcp"
}

resource "aws_vpc_security_group_ingress_rule" "mq_from_app" {
  security_group_id            = aws_security_group.this["mq"].id
  referenced_security_group_id = aws_security_group.this["app"].id
  from_port                    = 5671
  to_port                      = 5671
  ip_protocol                  = "tcp"
}

resource "aws_vpc_security_group_ingress_rule" "opensearch_from_app" {
  security_group_id            = aws_security_group.this["opensearch"].id
  referenced_security_group_id = aws_security_group.this["app"].id
  from_port                    = 443
  to_port                      = 443
  ip_protocol                  = "tcp"
}

resource "aws_vpc_security_group_ingress_rule" "efs_from_app" {
  security_group_id            = aws_security_group.this["efs"].id
  referenced_security_group_id = aws_security_group.this["app"].id
  from_port                    = 2049
  to_port                      = 2049
  ip_protocol                  = "tcp"
}

# Monitoring host: no inbound rules. Operators reach it through Systems Manager, not open ports.
# Outbound: scrape the application and HTTPS for package and AWS API access.
resource "aws_vpc_security_group_egress_rule" "monitoring_to_app" {
  security_group_id            = aws_security_group.this["monitoring"].id
  referenced_security_group_id = aws_security_group.this["app"].id
  from_port                    = var.app_port
  to_port                      = var.app_port
  ip_protocol                  = "tcp"
}

resource "aws_vpc_security_group_egress_rule" "monitoring_https" {
  security_group_id = aws_security_group.this["monitoring"].id
  cidr_ipv4         = "0.0.0.0/0"
  from_port         = 443
  to_port           = 443
  ip_protocol       = "tcp"
}
