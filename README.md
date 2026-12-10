# IronFlow

Multi-tenant gym membership management. Each gym registers its own workspace and manages members,
renewals and payments from a front-desk dashboard; WhatsApp welcome messages and expiry reminders
are automated through n8n. A platform super-admin can see every gym.

| Part       | Stack                                                      | Folder          |
| ---------- | ---------------------------------------------------------- | --------------- |
| API        | Spring Boot 4, Java 17, Spring Security + JWT, JPA, MySQL  | `backend/api`   |
| Web app    | React 19, Vite, Tailwind CSS 4                             | `frontend`      |
| Automation | n8n workflow (WhatsApp Cloud API)                          | `backend/n8n`   |

## Quick start (Docker)

Requires Docker with Compose v2.

```bash
cp .env.example .env
# Edit .env: replace every "change-me" value. Generate secrets with:
#   openssl rand -base64 48    # JWT_SECRET
#   openssl rand -hex 32       # N8N_API_KEY, N8N_ENCRYPTION_KEY, passwords

docker compose up --build -d
docker compose ps            # wait until mysql and api are "healthy"
```

| Service  | URL                              | Notes                                              |
| -------- | -------------------------------- | -------------------------------------------------- |
| Web app  | http://localhost:3000            | Proxies `/api` to the API (same origin, no CORS)   |
| API      | http://localhost:8080            | Localhost only. Health: `/actuator/health`         |
| n8n      | http://localhost:5678            | Localhost only. Create the owner account on first visit |

Sign in as the `ADMIN_USERNAME` / `ADMIN_PASSWORD` from `.env` (platform super-admin), or use
**Register Gym** to create a tenant workspace.

Stop with `docker compose down` (data is kept in volumes). `docker compose down -v` also deletes the data.

### Set up the WhatsApp automation

```bash
docker compose exec n8n n8n import:workflow --input=/workflows/ironflow-whatsapp-automation.json
```

The workflow reads `N8N_API_KEY` from the container environment, so there is nothing to edit in the JSON.
Then, in n8n (http://localhost:5678), you only need to:

1. Open the workflow and, on both WhatsApp nodes, attach your Meta WhatsApp credential and set your
   `phoneNumberId` (the file ships with `YOUR_WHATSAPP_CREDENTIAL_ID` / `YOUR_WHATSAPP_PHONE_NUMBER_ID`).
2. **Activate** the workflow. It is imported inactive; only an active workflow answers the
   `member-welcome` webhook the API calls.

Re-running the import command overwrites the workflow, so re-attach the credential afterwards.

What it does:

- **Welcome:** when a member is created, the API calls the n8n webhook (after the DB commit) and n8n sends the
  `gym_welcome` template.
- **Expiry reminder:** every day at 09:00 n8n calls `GET /api/members/expiring?days=3` (authenticated with
  `X-API-KEY`) and sends the `gym_renewal_reminder` template to members expiring in exactly 3 days. This call
  spans **all gyms** by design. Phone numbers are normalized to the last 10 digits with a `91` prefix.

> **Templates:** WhatsApp only allows business-initiated messages through **approved templates**. Create and
> get approved in Meta Business Manager, language `en`, each with 4 body variables in this order:
> `gym_welcome` and `gym_renewal_reminder` → `{{1}}` gym name, `{{2}}` member name, `{{3}}` plan, `{{4}}` expiry date.

## Local development

```bash
# 1. Database
docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d mysql

# 2. API (http://localhost:8080)
cd backend/api
cp .env.example .env         # set DB_USERNAME/DB_PASSWORD to the MYSQL_* values from the root .env
./mvnw spring-boot:run

# 3. Frontend (http://localhost:5173)
cd frontend
cp .env.example .env.local
npm ci && npm run dev
```

## Google sign-in (optional)

Users can sign in with "Continue with Google". The browser gets a Google **ID token**, the API verifies it
(signature, expiry, and that it was issued for *your* client id, with a verified e-mail) and returns the same
IronFlow JWT as password login, so roles and tenant isolation are unchanged.

1. In Google Cloud Console create an OAuth client of type **Web application** and add your site origins
   (e.g. `http://localhost:5173`, `http://localhost:3000`, your Vercel domain) under **Authorized JavaScript origins**.
2. Set the client id in the API (`GOOGLE_CLIENT_ID`) and in the frontend (`VITE_GOOGLE_CLIENT_ID`, same value; with
   Docker Compose the single `GOOGLE_CLIENT_ID` in `.env` feeds both). Leave it empty to disable Google sign-in.
3. The first sign-in with a Google account auto-creates a gym ("<Name>'s Gym") and an `ADMIN` user whose
   username is the e-mail; later sign-ins return the same gym. Google-only accounts have no password, so
   password login for them returns 401.
4. **Super-admin e-mail (optional):** set `SUPER_ADMIN_EMAIL` to the Google address of the platform owner. That
   verified address always signs in as `SUPER_ADMIN` (case-insensitive): an existing `ADMIN` row is upgraded in
   place, otherwise the user is created under the "IronFlow HQ" workspace. On startup the same e-mail is also linked
   to the seeded `ADMIN_USERNAME` account (unless another user already owns it), so that account can use Google too.
   Anyone who controls that Google account becomes super-admin, so use an account protected with 2-step verification.
5. A Google sign-in whose e-mail equals the username of an existing **password** account is refused (409), never
   auto-linked, because anyone can register a username that looks like someone else's e-mail.

**Existing databases:** Hibernate adds the new `email` and `auth_provider` columns itself, but it will not make
existing `NOT NULL` columns nullable. Run once:

```sql
ALTER TABLE gyms MODIFY phone VARCHAR(255) NULL;
ALTER TABLE admin_users MODIFY password VARCHAR(255) NULL;
```

## Configuration

All settings are environment variables. The root `.env` feeds Docker Compose; `backend/api/.env` feeds local runs.

| Variable                          | Required | Purpose                                                                   |
| --------------------------------- | :------: | ------------------------------------------------------------------------- |
| `JWT_SECRET`                      | yes      | HS256 signing key, **32+ characters** (the API refuses to start otherwise) |
| `N8N_API_KEY`                     | yes      | Shared secret for n8n's `X-API-KEY` header (blank values are rejected)     |
| `ADMIN_USERNAME`/`ADMIN_PASSWORD` | yes      | Super-admin seeded on first start                                         |
| `MYSQL_*` / `DB_*`                | yes      | Database name and credentials                                             |
| `N8N_ENCRYPTION_KEY`              | yes      | Encrypts n8n's stored credentials. Back it up.                            |
| `TZ`                              | no       | Gym timezone (default `Asia/Kolkata`). Expiry is a calendar date in this zone. |
| `CORS_ALLOWED_ORIGINS`            | no       | Only needed if the UI is served from a different origin than the API      |
| `SUPER_ADMIN_EMAIL`               | no       | Google e-mail that signs in as platform `SUPER_ADMIN`                      |
| `GOOGLE_CLIENT_ID`                | no       | Enables Google sign-in (also `VITE_GOOGLE_CLIENT_ID` for the frontend build) |
| `JPA_DDL_AUTO`                    | no       | `update` (default) auto-migrates the schema; see "Before production"      |

## Architecture notes

- **Tenancy:** every gym is a tenant. The JWT carries `gymId`; `JwtAuthFilter` puts it in a thread-local
  `TenantContext`, and every service query is scoped by it. Cross-tenant access returns 404, covered by
  `TenantIsolationTest`.
- **Roles:** `ADMIN` (one gym), `SUPER_ADMIN` (platform view at `/api/super-admin/**`), `AUTOMATION`
  (n8n, API key; may only call `/api/members/expiring`).
- **Soft delete:** deleting a member hides it but keeps its payments so revenue history stays correct.
  A deleted member's phone number can be registered again.
- **Rate limiting:** `/api/auth/**` is limited to 15 requests/minute per client IP (in-memory, per instance).
  Client IP comes from the trusted reverse proxy (`server.forward-headers-strategy=native`), not from a
  client-supplied header.

### API overview

| Method & path                            | Access                         |
| ---------------------------------------- | ------------------------------ |
| `POST /api/auth/login`                   | public                         |
| `POST /api/auth/google`                  | public (rate-limited)          |
| `POST /api/auth/register-gym`            | public (rate-limited)          |
| `GET/POST /api/members`                  | ADMIN, SUPER_ADMIN             |
| `PUT/DELETE /api/members/{id}`           | ADMIN, SUPER_ADMIN             |
| `POST /api/members/{id}/renew`           | ADMIN, SUPER_ADMIN             |
| `GET /api/members/{id}/payments`         | ADMIN, SUPER_ADMIN             |
| `GET /api/members/expiring?days=N`       | ADMIN, SUPER_ADMIN, AUTOMATION |
| `GET /api/dashboard/stats`               | ADMIN, SUPER_ADMIN             |
| `GET /api/super-admin/gyms`              | SUPER_ADMIN                    |
| `GET /actuator/health`                   | public                         |

## Testing and CI

```bash
cd backend/api && ./mvnw verify          # tests run on in-memory H2; no MySQL or env vars needed
cd frontend && npm run lint && npm run build
```

GitHub Actions (`.github/workflows/ci.yml`) runs the backend tests, frontend lint + build, and a Docker
build on every push and pull request. Dependabot keeps Maven, npm, Docker and Actions dependencies current.

## Before production

- **Existing databases:** older versions had a DB unique constraint on `members(gym_id, phone)` that broke
  re-adding a deleted member's number. Hibernate's `update` mode does not drop it. Run
  `SHOW INDEX FROM members;` and `ALTER TABLE members DROP INDEX <that_index_name>;` once.
- **Schema migrations:** `ddl-auto=update` is convenient but not safe for production. Adopt Flyway or
  Liquibase, then set `JPA_DDL_AUTO=validate`.
- **HTTPS:** terminate TLS in front of the web container (Caddy, Traefik, a cloud load balancer). Do not
  publish the API or n8n ports publicly.
- **Token storage:** the JWT is kept in `localStorage`, which is exposed to any XSS. Acceptable for an
  internal staff tool; consider httpOnly cookies if the threat model grows.
- **Open registration:** `POST /api/auth/register-gym` is public by design (self-serve signup). Add
  email/phone verification or an approval step if you do not want anyone creating tenants.
- **Scaling out:** the rate limiter is per instance; use a gateway or Redis-backed limiter for multiple replicas.
- **Backups:** back up the `ironflow_mysql_data` and `ironflow_n8n_data` volumes and your `.env`.

## Repository layout

```
.
├── backend/
│   ├── api/                 Spring Boot service (Dockerfile, pom.xml, mvnw)
│   └── n8n/                 Importable n8n workflow
├── frontend/                React app (Dockerfile + nginx.conf)
├── docker-compose.yml       Whole stack
├── docker-compose.dev.yml   Dev override (publishes MySQL on localhost)
├── .env.example             Compose settings template
└── .github/                 CI workflow and Dependabot
```
