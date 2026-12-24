# Remote state storage for every VProfile Terraform root (roadmap 2.04).
# This root keeps its own state locally (git-ignored) because it creates the bucket.

locals {
  state_bucket = "vprofile-tfstate-700628226144-ap-south-1"
}

resource "aws_s3_bucket" "tfstate" {
  bucket        = local.state_bucket
  force_destroy = false

  lifecycle {
    prevent_destroy = true
  }
}

resource "aws_s3_bucket_ownership_controls" "tfstate" {
  bucket = aws_s3_bucket.tfstate.id

  rule {
    object_ownership = "BucketOwnerEnforced"
  }
}

resource "aws_s3_bucket_public_access_block" "tfstate" {
  bucket                  = aws_s3_bucket.tfstate.id
  block_public_acls       = true
  block_public_policy     = true
  ignore_public_acls      = true
  restrict_public_buckets = true
}

resource "aws_s3_bucket_versioning" "tfstate" {
  bucket = aws_s3_bucket.tfstate.id

  versioning_configuration {
    status = "Enabled"
  }
}

# SSE-S3 (AES256) avoids a monthly KMS key charge; state holds no separate key material.
resource "aws_s3_bucket_server_side_encryption_configuration" "tfstate" {
  bucket = aws_s3_bucket.tfstate.id

  rule {
    apply_server_side_encryption_by_default {
      sse_algorithm = "AES256"
    }
    bucket_key_enabled = true
  }
}

# Keep old state versions for recovery for 90 days, then expire them.
resource "aws_s3_bucket_lifecycle_configuration" "tfstate" {
  bucket = aws_s3_bucket.tfstate.id

  rule {
    id     = "expire-old-state-versions"
    status = "Enabled"

    filter {}

    noncurrent_version_expiration {
      noncurrent_days = 90
    }

    abort_incomplete_multipart_upload {
      days_after_initiation = 7
    }
  }

  depends_on = [aws_s3_bucket_versioning.tfstate]
}

data "aws_iam_policy_document" "tfstate_tls_only" {
  statement {
    sid     = "DenyInsecureTransport"
    effect  = "Deny"
    actions = ["s3:*"]

    resources = [
      aws_s3_bucket.tfstate.arn,
      "${aws_s3_bucket.tfstate.arn}/*",
    ]

    principals {
      type        = "*"
      identifiers = ["*"]
    }

    condition {
      test     = "Bool"
      variable = "aws:SecureTransport"
      values   = ["false"]
    }
  }
}

resource "aws_s3_bucket_policy" "tfstate" {
  bucket = aws_s3_bucket.tfstate.id
  policy = data.aws_iam_policy_document.tfstate_tls_only.json

  depends_on = [aws_s3_bucket_public_access_block.tfstate]
}

# Least-privilege policy for Terraform backend access. Not attached to any user or role here;
# attach it to the deploying identity deliberately in a later step.
# Paths match the real state keys: <env>/<layer>/terraform.tfstate and its .tflock file.
data "aws_iam_policy_document" "tfstate_access" {
  statement {
    sid       = "ListStateBucketPrefixes"
    actions   = ["s3:ListBucket"]
    resources = [aws_s3_bucket.tfstate.arn]

    condition {
      test     = "StringLike"
      variable = "s3:prefix"
      values   = ["learning/*", "production/*"]
    }
  }

  statement {
    sid     = "ReadWriteStateAndLockObjects"
    actions = ["s3:GetObject", "s3:PutObject"]
    resources = [
      "${aws_s3_bucket.tfstate.arn}/learning/*",
      "${aws_s3_bucket.tfstate.arn}/production/*",
    ]
  }

  # Terraform deletes only its lock file. It never deletes the state file, so no delete on state.
  statement {
    sid     = "DeleteLockFilesOnly"
    actions = ["s3:DeleteObject"]
    resources = [
      "${aws_s3_bucket.tfstate.arn}/learning/*.tflock",
      "${aws_s3_bucket.tfstate.arn}/production/*.tflock",
    ]
  }
}

resource "aws_iam_policy" "tfstate_access" {
  name        = "vprofile-terraform-state-access"
  description = "Read and write VProfile Terraform state objects, and lock files, in the state bucket."
  policy      = data.aws_iam_policy_document.tfstate_access.json
}

output "state_bucket" {
  value = aws_s3_bucket.tfstate.bucket
}

output "state_access_policy_arn" {
  value = aws_iam_policy.tfstate_access.arn
}
