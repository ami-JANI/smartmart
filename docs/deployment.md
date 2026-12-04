# Deploying SmartMart on Render

SmartMart runs on [Render](https://render.com)'s free tier as one web service built from the `Dockerfile`. The database is a free PostgreSQL on [Neon](https://neon.tech), because Render's own free PostgreSQL is deleted after 30 days. Both are free and need no credit card.

`render.yaml` in the repository root is the Render Blueprint. It holds every setting except the secrets, which you type into Render once.

## How it differs from Docker Compose

| | Docker Compose (local) | Render (deployed) |
| --- | --- | --- |
| Database servers | Primary and streaming replica | One Neon database |
| Read-only transactions | Go to the replica | Go to the same database (`DB_REPLICA_URL` is left unset) |
| Port | 8080 | Whatever Render passes in `PORT` |
| Memory | No limit | 512 MB: Java heap capped at 70% (`JAVA_TOOL_OPTIONS`) |
| Password reset email | Link written to the log unless `BREVO_API_KEY` is set | Sent through Brevo's HTTPS API: Render's free plan blocks outbound SMTP (ports 25, 465 and 587) |
| Prometheus and Grafana | Included | Not deployed: `METRICS_PASSWORD` and `GRAFANA_URL` unset, so the scrape endpoint stays closed and there is no Open Grafana button. Administrators use the built-in **Monitoring** page (`/monitoring`): health of the app and database, uptime, memory, requests, sales and open alerts |

The routing code is unchanged. With no replica URL, the replica pool simply connects to the primary's database, so `@Transactional(readOnly = true)` still works. The health page shows both `primaryDatabase` and `replicaDatabase` as UP, with `inRecovery: false` on both.

## One-time setup

### 1. Create the database on Neon

1. Sign up at <https://neon.tech> (GitHub login works).
2. Create a project. Name it `smartmart`, PostgreSQL 16, region **AWS Asia Pacific (Singapore)**.
3. On the project dashboard, click **Connect**. Turn **Connection pooling off** so you get the direct connection string. It looks like:

   ```
   postgresql://neondb_owner:AbCdEf123@ep-cool-name-123456.ap-southeast-1.aws.neon.tech/neondb?sslmode=require
   ```

4. Split it into the three values Render needs:

   | Render variable | Value from the example |
   | --- | --- |
   | `DB_PRIMARY_URL` | `jdbc:postgresql://ep-cool-name-123456.ap-southeast-1.aws.neon.tech/neondb?sslmode=require` |
   | `DB_USER` | `neondb_owner` |
   | `DB_PASSWORD` | `AbCdEf123` |

   The URL starts with `jdbc:postgresql://` and has no user name or password in it.

Liquibase creates the tables the first time the application starts. Nothing needs to be run on Neon by hand.

### 2. Create the web service on Render

1. Sign up at <https://render.com> with GitHub, and allow Render to see the `smartmart` repository.
2. Click **New > Blueprint**, pick the `smartmart` repository and the `main` branch. Render reads `render.yaml`.
3. Render asks for the four secret values. Paste `DB_PRIMARY_URL`, `DB_USER` and `DB_PASSWORD` from step 1, and choose a strong `ADMIN_PASSWORD` for the `admin` login.
4. Click **Apply**. The first build takes about 5 to 10 minutes. When the log says `Started SmartMartApplication` and the service shows **Live**, open the URL at the top, for example `https://smartmart.onrender.com`.

If you would rather not use a Blueprint, **New > Web Service** works too: pick the repository, runtime **Docker**, instance type **Free**, region **Singapore**, health check path `/actuator/health/readiness`, and add every variable listed in `render.yaml` by hand.

### 3. Log in

- `admin` with the `ADMIN_PASSWORD` you chose.
- The demo logins from the README (`manager@smartmart.example`, `cashier@smartmart.example`, `stock@smartmart.example`, `demo@smartmart.example`, password `smartmart-demo`), because the Blueprint sets `LIQUIBASE_CONTEXTS=demo`. For a deployment without sample data, set it to `none` **before** the first start; demo data already loaded stays.

### 4. Turn on password reset email

The **Forgot password?** link on the login page emails a one-time link to the address an administrator saved on the user's form. Until these values are set, the link is only written to the **Logs** tab.

1. Sign up at <https://www.brevo.com> (the free plan sends 300 emails a day).
2. Under **Senders, domains and dedicated IPs > Senders**, add the address the emails should come from and confirm it from its inbox.
3. Under **SMTP & API > API keys**, create a key. It is shown once.
4. On Render, open the service, **Environment**, and set `BREVO_API_KEY` to the key, `MAIL_FROM` to the confirmed sender, and `APP_URL` to the service's address (for example `https://smartmart.onrender.com`, no trailing slash). Save; Render restarts the app.
5. As `admin`, give a user an email on **Users > Edit**, then try **Forgot password?** on the login page.

Mail from a free address (Gmail and similar) sent through Brevo can land in spam. Tell users to check there.

## Day to day

- **Every push to `main` redeploys** automatically. Pull requests do not.
- **The free service sleeps** after 15 minutes without visits. The next visit wakes it, which takes about a minute. Open the site a few minutes before a demo.
- **Neon also sleeps** after 5 minutes idle and wakes in about a second. Data is kept.
- **Logs** are under the service's **Logs** tab on Render. **Health** is at `/actuator/health/readiness`.
- To change a secret, open the service on Render, **Environment**, edit, and save. Render restarts the app.

## Troubleshooting

| Symptom | Likely cause |
| --- | --- |
| `Connection to ... refused` or `password authentication failed` | `DB_PRIMARY_URL` still contains `postgresql://user:pass@`, or `DB_USER`/`DB_PASSWORD` are wrong |
| `SSL ... required` | `?sslmode=require` is missing from the end of `DB_PRIMARY_URL` |
| Deploy fails with "Out of memory (used over 512Mi)" | `JAVA_TOOL_OPTIONS` was removed or changed; restore it from `render.yaml` |
| Page takes a minute to load | The service was asleep; wait for it to wake |
