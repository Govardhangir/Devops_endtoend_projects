# Core layer: networking and security groups (roadmap 2.05).
# Creating these resources requires the reviewed plan and approval. Apply happens in 2.16.

data "aws_availability_zones" "available" {
  state = "available"
}

module "vpc" {
  source = "../../../modules/vpc"

  name_prefix        = local.name_prefix
  cidr_block         = local.vpc_cidr
  availability_zones = slice(data.aws_availability_zones.available.names, 0, 3)
}

module "security_groups" {
  source = "../../../modules/security-groups"

  name_prefix = local.name_prefix
  vpc_id      = module.vpc.vpc_id
}
