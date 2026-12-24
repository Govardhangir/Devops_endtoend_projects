variable "name_prefix" {
  description = "Prefix for resource names, for example vprofile-learning."
  type        = string
}

variable "cidr_block" {
  description = "VPC CIDR block. Must be a /16 so the module can carve /24 subnets."
  type        = string

  validation {
    condition     = can(cidrnetmask(var.cidr_block)) && endswith(var.cidr_block, "/16")
    error_message = "cidr_block must be a /16 IPv4 CIDR."
  }
}

variable "availability_zones" {
  description = "Exactly three Availability Zones in the region."
  type        = list(string)

  validation {
    condition     = length(var.availability_zones) == 3
    error_message = "Provide exactly three availability zones."
  }
}
