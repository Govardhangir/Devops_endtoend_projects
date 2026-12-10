#!/bin/sh
set -eu
cd "$(dirname "$0")/../.."
username=${1:?Usage: sh docker/scripts/grant-admin.sh registered_username}
case "$username" in *[!a-zA-Z0-9_.-]*|'') echo "Invalid username" >&2; exit 1;; esac
# Grant only to an existing registered account; never create a default administrator.
docker compose exec -T -e ADMIN_USERNAME="$username" db01 sh -c '
  export MYSQL_PWD="$(cat /run/secrets/mysql_root_password)"
  mysql -u root accounts -e "INSERT IGNORE INTO user_role (user_id,role_id) SELECT u.id,r.id FROM user u CROSS JOIN role r WHERE u.username=\"$ADMIN_USERNAME\" AND r.name=\"ROLE_ADMIN\"; SELECT u.username,r.name FROM user u JOIN user_role ur ON u.id=ur.user_id JOIN role r ON r.id=ur.role_id WHERE u.username=\"$ADMIN_USERNAME\";"
'
