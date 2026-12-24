variable "name_prefix" {
  description = "Prefix for IAM role and policy names, for example vprofile-learning-core."
  type        = string
}

variable "environment" {
  description = "Environment name: learning or production. Used to scope resource ARNs."
  type        = string

  validation {
    condition     = contains(["learning", "production"], var.environment)
    error_message = "environment must be learning or production."
  }
}

variable "account_id" {
  description = "AWS account ID that owns the resources."
  type        = string
}

variable "region" {
  description = "AWS region."
  type        = string
  default     = "ap-south-1"
}

variable "ecr_repository_name" {
  description = "ECR repository for the application image (created in 2.07)."
  type        = string
  default     = "vprofile-app"
}

variable "opensearch_domain_name" {
  description = "OpenSearch domain name (created in 2.08). Empty uses vprofile-<env>-search."
  type        = string
  default     = ""
}

variable "transfer_bucket_name" {
  description = "Ansible transfer bucket (created in 2.11.05). Empty uses vprofile-<env>-ansible-transfer."
  type        = string
  default     = ""
}

variable "kms_key_arn" {
  description = "KMS key used for encryption (2.06.06). Empty means no KMS statements are added."
  type        = string
  default     = ""
}
