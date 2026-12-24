output "vpc_id" {
  value = aws_vpc.this.id
}

output "vpc_cidr" {
  value = aws_vpc.this.cidr_block
}

output "public_subnet_ids" {
  value = [for i in range(3) : aws_subnet.this["public-${i}"].id]
}

output "app_subnet_ids" {
  value = [for i in range(3) : aws_subnet.this["app-${i}"].id]
}

output "data_subnet_ids" {
  value = [for i in range(3) : aws_subnet.this["data-${i}"].id]
}

output "monitoring_subnet_ids" {
  value = [for i in range(3) : aws_subnet.this["monitoring-${i}"].id]
}

output "public_route_table_id" {
  value = aws_route_table.public.id
}

output "private_route_table_ids" {
  value = [for k in ["0", "1", "2"] : aws_route_table.private[k].id]
}
