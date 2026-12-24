provider "aws" {
  region              = "ap-south-1"
  allowed_account_ids = ["700628226144"]

  # Terraform runs as the learning deployer role (2.05.00), not as the admin user.
  assume_role {
    role_arn = "arn:aws:iam::700628226144:role/vprofile-tf-learning"
  }

  default_tags {
    tags = {
      Project     = var.project
      Environment = local.environment
      Owner       = var.owner
      ManagedBy   = "Terraform"
    }
  }
}
