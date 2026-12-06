# Deploy Clothing Shop on Docker/VPS

## Requirements

- Linux VPS with Docker Engine and Docker Compose plugin
- At least 4 GB RAM and 20 GB disk
- Optional SSH port 22 if ngrok is used as the only public entry
- No public port is required when using the ngrok profile

## 1. Create environment file

```bash
cp .env.example .env
nano .env
```

Set all required values:

- `ORACLE_PASSWORD`: Oracle SYS/SYSTEM password
- `APP_USER_PASSWORD`: password for Oracle schema user `CLOTHING_SHOP`
- `JWT_SECRET`: random secret with at least 32 characters
- `ADMIN_BOOTSTRAP_TOKEN`: random owner bootstrap token
- `ADMIN_RESET_KEY`: random emergency reset key
- `BOOTSTRAP_ADMIN_USERNAME`, `BOOTSTRAP_ADMIN_EMAIL`, `BOOTSTRAP_ADMIN_PASSWORD`: initial admin account
- `SITE_URL`, `CORS_ALLOWED_ORIGINS`, `SHOP_RESET_BASE_URL`: public domain or VPS URL
- Cloudinary credentials and SMTP credentials, if those features are used
- `NGROK_AUTHTOKEN` and optionally `NGROK_DOMAIN`, if the public tunnel profile is used

The deployment does not import `sql/ora_data.sql`, so a new database starts without demo products, invoices, or customer data.

## 2. Start

```bash
docker compose up -d --build
docker compose ps
docker compose logs -f oracle client-api admin-app web
```

Wait for Oracle to become healthy. The first boot creates `CLOTHING_SHOP` and runs `sql/ora_schema.sql` automatically.

The normal public entry is the ngrok HTTPS URL. Nginx is kept private inside Docker and only ngrok can expose it to the internet.

## Ngrok with one public port

1. Create an ngrok account and copy the authtoken.
2. Set `NGROK_AUTHTOKEN` in `.env`.
3. For a paid static subdomain, set `NGROK_DOMAIN` to only the hostname, for example `clothing-shop-demo.ngrok-free.app`.
4. Set `SITE_URL`, `CORS_ALLOWED_ORIGINS`, and `SHOP_RESET_BASE_URL` to the public HTTPS ngrok URL.
5. Start the tunnel:

```bash
docker compose --profile tunnel up -d --build
docker compose logs -f ngrok
```

After ngrok prints the public URL:

- Client: `https://<ngrok-host>/`
- Admin: `https://<ngrok-host>/admin`
- Login: `https://<ngrok-host>/login`

No host port mapping is used for Oracle or Nginx. Oracle is reachable only by the Docker network, and nginx is reachable only through Docker/ngrok. This satisfies a VPS that allows only one outbound setup or cannot expose inbound HTTP.

## 3. Persistence and updates

```bash
docker compose down
docker compose up -d --build
```

Do not use `docker compose down -v` unless database data and uploaded files are intentionally discarded.

Backup Oracle volume and application upload/private volumes regularly:

```bash
docker compose exec oracle rm -f /tmp/clothing-backup.dmp
docker compose exec oracle bash -lc 'expdp \"/ as sysdba\" DIRECTORY=DATA_PUMP_DIR DUMPFILE=clothing-backup-%U.dmp LOGFILE=clothing-backup.log SCHEMAS=CLOTHING_SHOP'
docker compose cp oracle:/opt/oracle/admin/FREE/dpdump ./backup/
```

The exact Oracle backup directory may vary by image; prefer a documented Oracle Data Pump export or host snapshot before production upgrades.

## 4. Database migration on an existing VPS

Stop application writers, back up Oracle, and manually run `sql/ora_schema.sql` as `CLOTHING_SHOP` using SQL*Plus or SQL Developer. Docker startup does not run migrations against an existing data volume.

## 5. Secret rotation

Update `.env`, then recreate services:

```bash
docker compose up -d --build --force-recreate
```
