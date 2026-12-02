# Installation Guide (Windows)

## 1. Requirements

- JDK 21.
- Apache CouchDB 3.x.
- Windows PowerShell.
- Git.
- VS Code (recommended).

## 2. CouchDB setup

1. Start CouchDB.
2. Open `http://localhost:5984/_utils`.
3. Sign in with your local CouchDB administrator account.
4. Create database `beauty_shop`.

## 3. Environment setup

At the repository root:

```powershell
Copy-Item .env.example backend\.env
```

Edit `backend/.env` and enter the CouchDB URL, username, password and database.
The root `.env.example` is for running the Backend locally; `compose.env.example`
is a separate template for Docker Compose. Local `.env` files are excluded from
Git.

Spring Boot does not automatically parse an arbitrary `.env` file. Use the provided script so the variables are loaded into the process environment:

```powershell
.\scripts\run-backend.ps1
```

## 4. Backend build / test

```powershell
cd backend\beautyshop-backend
.\mvnw.cmd clean verify
```

## 5. Frontend

Open `frontend` in VS Code and run `login.html` using Live Server. Use `http://127.0.0.1:5500` or `http://localhost:5500` to match the CORS configuration.

## 6. Create indexes and sample documents

From repository root:

```powershell
.\database\scripts\create-indexes.ps1
.\database\scripts\import-samples.ps1 -WhatIf
.\database\scripts\import-samples.ps1
.\database\scripts\benchmark-mango.ps1
```

Sample import skips existing IDs beginning with `sample_`.

## 7. Common issues

- **401 from CouchDB:** check username/password in `backend/.env`.
- **Database not found:** create `beauty_shop` in Fauxton.
- **Backend cannot connect:** confirm CouchDB is running and `COUCHDB_URL` is correct.
- **CORS error:** open Frontend through Live Server on port 5500; do not open HTML using `file://`.
- **Java version error:** verify `java -version` reports JDK 21.

## 8. Shared team demo with Docker Compose

For a shared database, start the Compose stack on one always-on team server.
The CouchDB service has no published host port; only the web service is exposed.
Teammates open the shared web URL and use the same Backend and CouchDB.

1. Install Docker Engine and the Docker Compose plugin on the host server.
2. Copy `compose.env.example` to `.env`. Replace every `CHANGE_ME` value with a
   unique secret before starting the stack. Keep `.env` out of Git.
3. Start the stack from the repository root:

   ```sh
   docker compose up --build -d
   ```

4. Open `http://localhost:8081` on the host (or the port configured by
   `WEB_PORT`). On first startup, Compose creates
   the database, CouchDB app user, indexes and sample documents. The backend
   creates the initial admin account only if the database has no users. Sign in
   with the bootstrap credentials from `.env` and immediately change the
   password. Then set `BEAUTYSHOP_BOOTSTRAP_ADMIN_ENABLED=false` in `.env` and
   recreate the backend container to remove the temporary bootstrap secret
   from its runtime configuration:

   ```sh
   docker compose up -d --force-recreate backend
   ```
5. To let teammates connect over a trusted LAN or private VPN, set
   `WEB_BIND=0.0.0.0` in `.env`, restart the stack, and share the host's private
   address. Do not expose this plain-HTTP demo port directly to the public
   Internet; use a VPN or HTTPS reverse proxy for remote access.

The database persists in the `couchdb_data` Docker volume. `docker compose down`
keeps it; `docker compose down -v` deletes the database and all demo data.
Re-run database setup after changing index or sample files:

```sh
docker compose run --rm couchdb-init
```
