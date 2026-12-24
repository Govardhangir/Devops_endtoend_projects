# Deployment roles for Terraform (roadmap 2.04 audit follow-up).
# One role per environment. Each role reads and writes only its own state paths.
# Roles use short-lived credentials through sts:AssumeRole, so no access keys are created or stored.

locals {
  deployer_envs   = toset(["learning", "production"])
  admin_principal = "arn:aws:iam::700628226144:user/vprofile-admin"
}

data "aws_iam_policy_document" "deployer_trust" {
  statement {
    sid     = "AllowAdminToAssume"
    actions = ["sts:AssumeRole"]

    principals {
      type        = "AWS"
      identifiers = [local.admin_principal]
    }
  }
}

resource "aws_iam_role" "deployer" {
  for_each = local.deployer_envs

  name                 = "vprofile-tf-${each.key}"
  description          = "Terraform deployer for the ${each.key} environment: state access only for now."
  assume_role_policy   = data.aws_iam_policy_document.deployer_trust.json
  max_session_duration = 3600
}

data "aws_iam_policy_document" "deployer_state" {
  for_each = local.deployer_envs

  statement {
    sid       = "ListOwnPrefix"
    actions   = ["s3:ListBucket"]
    resources = [aws_s3_bucket.tfstate.arn]

    condition {
      test     = "StringLike"
      variable = "s3:prefix"
      values   = ["${each.key}/*"]
    }
  }

  statement {
    sid       = "ReadWriteOwnState"
    actions   = ["s3:GetObject", "s3:PutObject"]
    resources = ["${aws_s3_bucket.tfstate.arn}/${each.key}/*"]
  }

  statement {
    sid       = "DeleteOwnLockFilesOnly"
    actions   = ["s3:DeleteObject"]
    resources = ["${aws_s3_bucket.tfstate.arn}/${each.key}/*.tflock"]
  }

  # Read-only EC2 describe calls in ap-south-1, so terraform plan can refresh and compare network resources.
  # Create and modify permissions are added in 2.16 with the reviewed apply.
  statement {
    sid       = "ReadNetworkForPlanOnly"
    actions   = ["ec2:Describe*"]
    resources = ["*"]

    condition {
      test     = "StringEquals"
      variable = "aws:RequestedRegion"
      values   = ["ap-south-1"]
    }
  }
}

resource "aws_iam_policy" "deployer_state" {
  for_each = local.deployer_envs

  name        = "vprofile-tf-${each.key}-state"
  description = "State access for the ${each.key} Terraform deployer."
  policy      = data.aws_iam_policy_document.deployer_state[each.key].json
}

resource "aws_iam_role_policy_attachment" "deployer_state" {
  for_each = local.deployer_envs

  role       = aws_iam_role.deployer[each.key].name
  policy_arn = aws_iam_policy.deployer_state[each.key].arn
}

output "deployer_role_arns" {
  value = { for k, r in aws_iam_role.deployer : k => r.arn }
}
