#!/bin/sh
set -eu
cd "$(dirname "$0")/../.."
umask 077
backup_dir=".backups/$(date -u +%Y%m%dT%H%M%SZ)"
mkdir -p "$backup_dir"
docker compose exec -T db01 sh -c '
  export MYSQL_PWD="$(cat /run/secrets/mysql_root_password)"
  exec mysqldump -u root --single-transaction --no-tablespaces --set-gtid-purged=OFF accounts
' > "$backup_dir/accounts.sql"
gzip "$backup_dir/accounts.sql"
docker compose exec -T app tar -C /usr/local/tomcat/tmpFiles -czf - . > "$backup_dir/uploads.tar.gz"
echo "Database and upload backup written to $backup_dir. Copy it to encrypted off-host storage."
