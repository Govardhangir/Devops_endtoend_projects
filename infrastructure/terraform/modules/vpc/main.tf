# VPC with DNS support, an Internet Gateway, four subnet tiers across three AZs, and route tables.
# No NAT Gateway and no interface VPC endpoints are created here. They are planned in the README
# and added only with approval (roadmap 2.05.09 and 2.16.07).

resource "aws_vpc" "this" {
  cidr_block           = var.cidr_block
  enable_dns_support   = true
  enable_dns_hostnames = true

  tags = {
    Name = "${var.name_prefix}-vpc"
  }
}

# Terraform removes the default security group's allow-all rules, so the default group denies everything.
resource "aws_default_security_group" "this" {
  vpc_id = aws_vpc.this.id
}

resource "aws_internet_gateway" "this" {
  vpc_id = aws_vpc.this.id

  tags = {
    Name = "${var.name_prefix}-igw"
  }
}

locals {
  # Third-octet offset per tier: public 0-2, app 10-12, data 20-22, monitoring 30-32.
  tier_offset = {
    public     = 0
    app        = 10
    data       = 20
    monitoring = 30
  }

  az_letters = ["a", "b", "c"]

  subnets = {
    for pair in setproduct(keys(local.tier_offset), range(3)) :
    "${pair[0]}-${pair[1]}" => {
      tier     = pair[0]
      az_index = pair[1]
      cidr     = cidrsubnet(var.cidr_block, 8, local.tier_offset[pair[0]] + pair[1])
    }
  }
}

resource "aws_subnet" "this" {
  for_each = local.subnets

  vpc_id                  = aws_vpc.this.id
  cidr_block              = each.value.cidr
  availability_zone       = var.availability_zones[each.value.az_index]
  map_public_ip_on_launch = false

  tags = {
    Name = "${var.name_prefix}-${each.value.tier}-${local.az_letters[each.value.az_index]}"
    Tier = each.value.tier
  }
}

resource "aws_route_table" "public" {
  vpc_id = aws_vpc.this.id

  tags = {
    Name = "${var.name_prefix}-public-rt"
  }
}

resource "aws_route" "public_internet" {
  route_table_id         = aws_route_table.public.id
  destination_cidr_block = "0.0.0.0/0"
  gateway_id             = aws_internet_gateway.this.id
}

resource "aws_route_table_association" "public" {
  for_each = { for k, s in local.subnets : k => s if s.tier == "public" }

  subnet_id      = aws_subnet.this[each.key].id
  route_table_id = aws_route_table.public.id
}

# One private route table per AZ. None has a default route until NAT is approved.
resource "aws_route_table" "private" {
  for_each = toset(["0", "1", "2"])

  vpc_id = aws_vpc.this.id

  tags = {
    Name = "${var.name_prefix}-private-rt-${local.az_letters[tonumber(each.key)]}"
  }
}

resource "aws_route_table_association" "private" {
  for_each = { for k, s in local.subnets : k => s if s.tier != "public" }

  subnet_id      = aws_subnet.this[each.key].id
  route_table_id = aws_route_table.private[tostring(each.value.az_index)].id
}
