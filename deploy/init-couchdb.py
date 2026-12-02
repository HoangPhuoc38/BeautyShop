import base64
import json
import os
import pathlib
import time
import urllib.error
import urllib.parse
import urllib.request


BASE_URL = os.environ["COUCHDB_URL"].rstrip("/")
ADMIN_USERNAME = os.environ["COUCHDB_ADMIN_USERNAME"]
ADMIN_PASSWORD = os.environ["COUCHDB_ADMIN_PASSWORD"]
APP_USERNAME = os.environ["COUCHDB_APP_USERNAME"]
APP_PASSWORD = os.environ["COUCHDB_APP_PASSWORD"]
DATABASE = os.environ.get("COUCHDB_DATABASE", "beauty_shop")
INDEX_DIR = pathlib.Path("/app/indexes")
SEED_DIR = pathlib.Path("/app/seed")


def request(path, method="GET", payload=None, username=None, password=None):
    user = username or ADMIN_USERNAME
    secret = password or ADMIN_PASSWORD
    auth = base64.b64encode(f"{user}:{secret}".encode()).decode()
    data = None if payload is None else json.dumps(payload).encode()
    req = urllib.request.Request(
        f"{BASE_URL}{path}",
        data=data,
        headers={
            "Authorization": f"Basic {auth}",
            "Content-Type": "application/json",
        },
        method=method,
    )
    try:
        with urllib.request.urlopen(req, timeout=10) as response:
            body = response.read()
            return response.status, json.loads(body.decode()) if body else {}
    except urllib.error.HTTPError as error:
        body = error.read()
        try:
            detail = json.loads(body.decode())
        except (UnicodeDecodeError, json.JSONDecodeError):
            detail = body.decode(errors="replace")
        return error.code, detail


def wait_for_couchdb():
    for _ in range(60):
        try:
            status, _ = request("/")
            if status == 200:
                return
        except (OSError, urllib.error.URLError):
            pass
        time.sleep(2)
    raise RuntimeError("CouchDB did not become ready within 120 seconds.")


def create_database():
    status, result = request(
        f"/{urllib.parse.quote(DATABASE, safe='')}",
        method="PUT",
    )
    if status not in (201, 202, 412):
        raise RuntimeError(f"Could not create database: {result}")


def ensure_users_database():
    status, result = request("/_users", method="PUT")
    if status not in (201, 202, 412):
        raise RuntimeError(f"Could not create CouchDB users database: {result}")


def ensure_app_user():
    user_id = "org.couchdb.user:" + APP_USERNAME
    user_path = "/_users/" + urllib.parse.quote(user_id, safe="")
    status, current = request(user_path)
    if status not in (200, 404):
        raise RuntimeError(f"Could not read CouchDB application user: {current}")

    user = {
        "_id": user_id,
        "name": APP_USERNAME,
        "password": APP_PASSWORD,
        "roles": [],
        "type": "user",
    }
    if status == 200:
        user["_rev"] = current["_rev"]

    status, result = request(user_path, method="PUT", payload=user)
    if status not in (201, 202):
        raise RuntimeError(f"Could not create CouchDB application user: {result}")


def restrict_database_access():
    security = {
        "admins": {"names": [ADMIN_USERNAME], "roles": []},
        "members": {"names": [APP_USERNAME], "roles": []},
    }
    status, result = request(
        f"/{urllib.parse.quote(DATABASE, safe='')}/_security",
        method="PUT",
        payload=security,
    )
    if status not in (200, 201, 202):
        raise RuntimeError(f"Could not configure database access: {result}")


def create_indexes():
    for path in sorted(INDEX_DIR.glob("*.json")):
        definition = json.loads(path.read_text(encoding="utf-8"))
        status, result = request(
            f"/{urllib.parse.quote(DATABASE, safe='')}/_index",
            method="POST",
            payload=definition,
        )
        if status not in (200, 201):
            raise RuntimeError(f"Could not create index {path.name}: {result}")
        print(f"Index {definition['name']}: {result.get('result', 'ready')}")


def import_samples():
    for path in sorted(SEED_DIR.glob("*.sample.json")):
        sample = json.loads(path.read_text(encoding="utf-8"))
        for document in sample.get("docs", []):
            doc_id = document.get("_id")
            invoice_id = document.get("invoice_id")
            is_sample_document = (
                isinstance(doc_id, str) and doc_id.startswith("sample_")
            )
            is_sample_payment = (
                document.get("type") == "payment_transaction"
                and isinstance(invoice_id, str)
                and invoice_id.startswith("HD")
                and doc_id == "payment_" + invoice_id
            )
            if not is_sample_document and not is_sample_payment:
                raise RuntimeError(f"Unexpected sample document ID in {path.name}.")

            encoded_id = urllib.parse.quote(doc_id, safe="")
            status, _ = request(
                f"/{urllib.parse.quote(DATABASE, safe='')}/{encoded_id}"
            )
            if status == 200:
                continue
            if status != 404:
                raise RuntimeError(f"Could not check sample document {doc_id}.")

            status, result = request(
                f"/{urllib.parse.quote(DATABASE, safe='')}/{encoded_id}",
                method="PUT",
                payload=document,
            )
            if status not in (201, 202):
                raise RuntimeError(f"Could not import sample document {doc_id}: {result}")


def main():
    wait_for_couchdb()
    create_database()
    ensure_users_database()
    ensure_app_user()
    restrict_database_access()
    create_indexes()
    import_samples()
    print(f"Database {DATABASE} is ready for the BeautyShop backend.")


if __name__ == "__main__":
    main()
