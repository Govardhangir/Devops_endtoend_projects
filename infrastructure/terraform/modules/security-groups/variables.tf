variable "name_prefix" {
  description = "Prefix for security group names, for example vprofile-learning."
  type        = string
}

variable "vpc_id" {
  description = "VPC that owns the security groups."
  type        = string
}

variable "app_port" {
  description = "HTTP port the application listens on inside the container."
  type        = number
  default     = 8080
}
