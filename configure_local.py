"""Generate unique development credentials; never commit generated files."""
from pathlib import Path
import json
import secrets
root = Path(__file__).resolve().parent
env_file = root / ".env"
realm_file = root / "keycloak" / "realm.local.json"
if env_file.exists() or realm_file.exists():
    raise SystemExit("Local configuration already exists. Preserve it and do not overwrite.")
values = {
    "KC_BOOTSTRAP_ADMIN_PASSWORD": secrets.token_urlsafe(32),
    "CREDIT_BOT_SECRET": secrets.token_urlsafe(32),
    "CLIENT_DEMO_PASSWORD": secrets.token_urlsafe(24),
    "CLIENT2_DEMO_PASSWORD": secrets.token_urlsafe(24),
    "CONSEILLER_DEMO_PASSWORD": secrets.token_urlsafe(24),
}
keys = {"client-demo": "CLIENT_DEMO_PASSWORD", "client2-demo": "CLIENT2_DEMO_PASSWORD", "conseiller-demo": "CONSEILLER_DEMO_PASSWORD"}
realm = json.loads((root / "keycloak" / "realm.template.json").read_text(encoding="utf-8"))
for client in realm["clients"]:
    if client["clientId"] == "bot-demo":
        client["secret"] = values["CREDIT_BOT_SECRET"]
for user in realm["users"]:
    if user["username"] in keys:
        user["credentials"] = [{"type": "password", "value": values[keys[user["username"]]], "temporary": False}]
with env_file.open("x", encoding="utf-8") as f:
    f.write("\n".join(f"{k}={v}" for k,v in values.items()) + "\n")
with realm_file.open("x", encoding="utf-8") as f:
    json.dump(realm, f, indent=2)
print("Local configuration generated. Read .env locally; never share it.")
