provider "aws" {
  region              = "ap-south-1"
  allowed_account_ids = ["700628226144"]

  default_tags {
    tags = {
      Project     = var.project
      Environment = local.environment
      Owner       = var.owner
      ManagedBy   = "Terraform"
    }
  }
}
