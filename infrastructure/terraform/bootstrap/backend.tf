terraform {
  # Settings come from backend.hcl (git-ignored). Init with: terraform init -backend-config=backend.hcl
  backend "s3" {}
}
