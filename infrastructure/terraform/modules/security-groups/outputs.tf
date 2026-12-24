output "alb_sg_id" {
  value = aws_security_group.this["alb"].id
}

output "app_sg_id" {
  value = aws_security_group.this["app"].id
}

output "rds_sg_id" {
  value = aws_security_group.this["rds"].id
}

output "memcached_sg_id" {
  value = aws_security_group.this["memcached"].id
}

output "mq_sg_id" {
  value = aws_security_group.this["mq"].id
}

output "opensearch_sg_id" {
  value = aws_security_group.this["opensearch"].id
}

output "efs_sg_id" {
  value = aws_security_group.this["efs"].id
}

output "monitoring_sg_id" {
  value = aws_security_group.this["monitoring"].id
}
