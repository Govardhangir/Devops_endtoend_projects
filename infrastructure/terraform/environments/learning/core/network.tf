# Network CIDR for this environment. Learning and production never overlap.
locals {
  vpc_cidr = "10.10.0.0/16"
}
