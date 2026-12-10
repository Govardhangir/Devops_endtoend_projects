#!/bin/bash
set -eu
export ELASTIC_PASSWORD_FILE=$(mktemp)
cp /run/secrets/elastic_password "$ELASTIC_PASSWORD_FILE"
chmod 400 "$ELASTIC_PASSWORD_FILE"
exec /bin/tini -- /usr/local/bin/docker-entrypoint.sh "$@"
