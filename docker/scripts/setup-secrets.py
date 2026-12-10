#!/usr/bin/env python3
"""Generate local Compose secret files without displaying their contents."""
from pathlib import Path
import os
import secrets

root = Path(__file__).resolve().parents[2] / "secrets"
root.mkdir(mode=0o700 if os.name != "nt" else 0o777, exist_ok=True)
for name in ("mysql_root_password", "db_password", "rabbitmq_password", "elastic_password", "elasticsearch_password"):
    path = root / name
    if not path.exists():
        with path.open("x") as output:
            output.write(secrets.token_hex(32))
        # Compose bind-mounted secrets must be readable by each image's non-root UID.
        # The enclosing directory is accessible only to the deployment owner.
        if os.name != "nt":
            os.chmod(path, 0o444)
print("Secret files ready. Existing values were preserved.")
