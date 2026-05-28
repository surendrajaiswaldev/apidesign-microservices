# Getting Started

A step-by-step setup guide for `apidesign-microservices`. Assumes you have **no prior PostgreSQL or Docker knowledge** — every command is explained.

If you've worked with Spring Boot + Postgres before, the top-level [README.md](./README.md) has the short version.

---

## Table of contents

1. [What you're about to run](#1-what-youre-about-to-run)
2. [Prerequisites](#2-prerequisites)
3. [Get the code](#3-get-the-code)
4. [A 60-second PostgreSQL primer](#4-a-60-second-postgresql-primer)
5. [Start the infrastructure](#5-start-the-infrastructure)
6. [Connect to PostgreSQL](#6-connect-to-postgresql)
7. [Understand the database schema](#7-understand-the-database-schema)
8. [Run the four backend services](#8-run-the-four-backend-services)
9. [Run the React UI](#9-run-the-react-ui)
10. [End-to-end demo flow](#10-end-to-end-demo-flow)
11. [Tour the observability stack](#11-tour-the-observability-stack)
12. [Cheat sheet of common commands](#12-cheat-sheet-of-common-commands)
13. [Troubleshooting](#13-troubleshooting)

---

## 1. What you're about to run

Four small Java services, one PostgreSQL database (with four schemas, one per service), an observability stack, and a React frontend.

```
┌─────────────────────────────────────────────────────────────┐
│  React UI (Vite dev server, port 5173)                     │
└──────────────────┬──────────────────────────────────────────┘
                   │ HTTPS/JSON
   ┌───────────────┼─────────────────┬─────────────────┐
   ▼               ▼                 ▼                 ▼
auth (8081)   user (8082)      product (8083)    order (8084)
   │             │                  │                 │
   ▼             ▼                  ▼                 ▼
auth_db       user_db           product_db         order_db
(all four are databases inside a single PostgreSQL container, port 5432)

Plus observability:
  Prometheus (9090) — metrics
  Loki       (3100) — logs
  Tempo      (3200) — traces
  Grafana    (3000) — dashboards that read from all three
```

You'll start the infrastructure with one Docker command, then start each Java service one terminal at a time, then start the React UI.

---

## 2. Prerequisites

Install these once. The links go to official docs.

| Tool | Minimum version | Check with | Install on macOS | Install on Linux | Install on Windows |
|---|---|---|---|---|---|
| **Java** | 21 | `java -version` | `brew install openjdk@21` | `sudo apt install openjdk-21-jdk` | [Adoptium](https://adoptium.net/) |
| **Maven** | 3.9+ | `mvn -version` | `brew install maven` | `sudo apt install maven` | [Apache Maven](https://maven.apache.org/install.html) |
| **Docker Desktop** | 4.x | `docker --version` and `docker compose version` | [Docker Desktop](https://www.docker.com/products/docker-desktop/) | `sudo apt install docker.io docker-compose-plugin` | [Docker Desktop](https://www.docker.com/products/docker-desktop/) |
| **Node.js** | 20+ | `node -v` | `brew install node@20` | use `nvm` or apt | [nodejs.org](https://nodejs.org/) |
| **Git** | any recent | `git --version` | preinstalled or `brew install git` | preinstalled or `sudo apt install git` | [git-scm.com](https://git-scm.com/) |

> **What is Docker?** Docker runs other people's pre-packaged software (databases, log collectors, etc.) in isolated containers on your machine. Instead of installing PostgreSQL on your laptop, we download a PostgreSQL "image" and run it as a container. When you're done, you delete the container and your laptop is untouched.

### Verify everything is installed

Open a fresh terminal and run:

```bash
java -version       # expect: openjdk version "21..."
mvn -version        # expect: Apache Maven 3.9+
docker --version    # expect: Docker version 24+ or 25+
docker compose version  # expect: Docker Compose version v2.x+
node -v             # expect: v20.x or v22.x
git --version
```

If any of those fail, fix that one before continuing.

> **Important:** Docker Desktop must be **running** (the icon visible in your menu bar / system tray). On a fresh boot, open Docker Desktop and wait until it says "Docker Desktop is running" before continuing.

---

## 3. Get the code

```bash
# Clone or already have it. The project lives at:
cd /Users/somindrajaiswal/workspace/somi_personal/suru/apidesign-microservices

# Take a look:
ls
# You should see: pom.xml, docker-compose.yml, README.md, GETTING_STARTED.md,
# observability/, common-dto/, auth-service/, user-service/, product-service/,
# order-service/, web/
```

The project is a **Maven multi-module project** plus a React app at `web/`. Each `*-service/` folder is one independent Spring Boot application.

---

## 4. A 60-second PostgreSQL primer

If you're new to PostgreSQL, here's enough to follow the rest of the guide.

**PostgreSQL** ("Postgres" for short) is a relational database, like MySQL or Oracle. It stores data in **tables** with **rows** and **columns**.

Key concepts:

- **Server** — the Postgres process running somewhere (in our case, inside a Docker container on your laptop, listening on port 5432).
- **Database** — a named bucket of tables. One Postgres server can host many databases. In our setup, the server hosts four: `auth_db`, `user_db`, `product_db`, `order_db` — one per service.
- **User / role** — Postgres calls login accounts "roles." Our setup uses one role named `postgres` (which is the default superuser) with password `postgres`. That's fine for local development; in production you'd create dedicated users per database.
- **Schema** — a namespace inside a database. By default, every database has a `public` schema; we use that throughout. (Don't confuse "schema" with "structure" — in Postgres, "schema" is technically a namespace, but informally people use "schema" to mean "the structure of your tables.")
- **Migration** — versioned SQL files that create and evolve tables over time. We use a tool called **Flyway** for this. You don't write `CREATE TABLE` by hand; Flyway runs the SQL files in `*-service/src/main/resources/db/migration/V1__*.sql`, `V2__*.sql`, etc. automatically when each service starts up.

**You will not be creating databases, users, or tables manually.** Docker creates the four databases on first startup. Each Spring Boot service runs Flyway on startup to create its tables. Your job is just to start things and verify they work.

---

## 5. Start the infrastructure

The infrastructure = PostgreSQL + the observability stack (Prometheus, Loki, Promtail, Tempo, Grafana). It all runs as Docker containers via `docker compose`.

### Two modes — pick one

| Mode | What runs in Docker | What runs on host (via Maven) | When to use |
|---|---|---|---|
| **Hybrid (recommended for development)** | Postgres + observability stack | The 4 Spring Boot services | Fast iteration — restart a service in seconds, attach a debugger easily |
| **Full Docker** | Everything including the 4 services | Nothing | Closer to production; one command brings up the whole world |

Start with **hybrid** for now; switch to full Docker once you're comfortable.

### Hybrid mode — start infrastructure only

```bash
cd /Users/somindrajaiswal/workspace/somi_personal/suru/apidesign-microservices
docker compose up -d postgres prometheus loki promtail tempo grafana
```

The `-d` flag means "detached" — containers run in the background. To see the logs of a specific container, run `docker compose logs -f postgres` (Ctrl-C to stop following).

### Verify the containers are running

```bash
docker compose ps
```

Expected output (status column should say "running" or "healthy"):

```
NAME          SERVICE      STATUS       PORTS
postgres      postgres     running      0.0.0.0:5432->5432/tcp
prometheus    prometheus   running      0.0.0.0:9090->9090/tcp
loki          loki         running      0.0.0.0:3100->3100/tcp
promtail      promtail     running
tempo         tempo        running      0.0.0.0:3200->3200/tcp, 4317-4318
grafana       grafana      running      0.0.0.0:3000->3000/tcp
```

If anything says `Exited` or `Restarting`, run `docker compose logs <name>` to see why.

### Verify PostgreSQL specifically

PostgreSQL has a health check; it must say `(healthy)` before you start the services (otherwise Flyway will fail to connect).

```bash
docker compose ps postgres
# Look for "(healthy)" in the STATUS column. If it says "(health: starting)",
# wait 10 seconds and run again.
```

You can also confirm the four databases exist:

```bash
docker exec -it $(docker compose ps -q postgres) psql -U postgres -l
```

Expected output (abbreviated — `\l` lists databases):

```
       Name        |  Owner   | Encoding | ...
-------------------+----------+----------+ ...
 auth_db           | postgres | UTF8     | ...
 order_db          | postgres | UTF8     | ...
 product_db        | postgres | UTF8     | ...
 user_db           | postgres | UTF8     | ...
 postgres          | postgres | UTF8     | ...
 template0         | postgres | UTF8     | ...
 template1         | postgres | UTF8     | ...
```

The four `*_db` rows are yours. `postgres`, `template0`, `template1` are built-in.

> **What just happened?** When the `postgres` container started for the first time, Docker ran the SQL script at `observability/postgres-init.sql` (mounted into a special directory Postgres watches), which created the four databases. This only happens on **first** startup — on subsequent starts the data is preserved in a Docker volume named `pgdata`.

---

## 6. Connect to PostgreSQL

You don't need to do this to run the app — but you'll want to inspect tables while debugging.

### Option A — Command line (`psql`)

`psql` is the official PostgreSQL CLI. It's installed inside the postgres container, so we use `docker exec` to run it.

```bash
docker exec -it $(docker compose ps -q postgres) psql -U postgres -d auth_db
```

You'll see a prompt like:

```
psql (16.x)
Type "help" for help.

auth_db=#
```

You're now inside `auth_db`. Useful commands (psql has its own slash-prefixed commands, separate from SQL):

| Command | What it does |
|---|---|
| `\l` | List all databases |
| `\c user_db` | Connect to a different database (here, `user_db`) |
| `\dt` | List all tables in the current database |
| `\d credentials` | Describe one table (columns, types, indexes, constraints) |
| `\dn` | List schemas |
| `\du` | List users/roles |
| `SELECT * FROM credentials LIMIT 5;` | Run any SQL — semicolon required |
| `\timing` | Toggle showing query execution time |
| `\q` | Quit |

Connection parameters (for any tool):

| Param | Value |
|---|---|
| Host | `localhost` (from your laptop) or `postgres` (from another container) |
| Port | `5432` |
| User | `postgres` |
| Password | `postgres` |
| Database | one of `auth_db`, `user_db`, `product_db`, `order_db` |

### Option B — GUI tool (DBeaver, pgAdmin, DataGrip, etc.)

Install one of:
- **DBeaver Community** (free, cross-platform): https://dbeaver.io/download/
- **pgAdmin 4** (free, official): https://www.pgadmin.org/download/
- **DataGrip** (JetBrains, paid)

Create a new PostgreSQL connection with the parameters from the table above. Connect once to each of the four databases (or connect to the server and switch databases from the tree view).

### What's in the databases right after first startup?

Right after `docker compose up -d` and **before** you start the services, each of the four `*_db` databases is **empty** (no tables). The tables only get created when each service starts up and runs its Flyway migrations.

You'll see this happen in Step 8.

---

## 7. Understand the database schema

Migration files live alongside each service. You don't run these manually — Spring Boot runs Flyway on startup, which applies them in order.

```
auth-service/src/main/resources/db/migration/
  V1__init.sql              (placeholder — confirms Flyway is wired)
  V2__credentials.sql       (creates credentials table)
  V3__refresh_tokens.sql    (creates refresh_tokens table)

user-service/src/main/resources/db/migration/
  V1__init.sql
  V2__user_profiles.sql

product-service/src/main/resources/db/migration/
  V1__init.sql
  V2__products.sql          (also seeds 5 products)

order-service/src/main/resources/db/migration/
  V1__init.sql
  V2__orders.sql
  V3__order_items.sql
```

### What Flyway adds to your database

After Flyway runs, every database also has a `flyway_schema_history` table that records which migrations have been applied:

```sql
-- inside psql, connected to auth_db:
SELECT version, description, success, installed_on FROM flyway_schema_history;
```

That's how Flyway knows not to run the same migration twice on subsequent startups.

### High-level schema across all four DBs

| Database | Tables | Purpose |
|---|---|---|
| `auth_db` | `credentials`, `refresh_tokens`, `flyway_schema_history` | Email + bcrypt password hash + roles, plus refresh-token rotation history |
| `user_db` | `user_profiles`, `flyway_schema_history` | First/last name, phone, address — keyed by `auth_user_id` from auth_db |
| `product_db` | `products`, `flyway_schema_history` | Product catalog (5 rows seeded) |
| `order_db` | `orders`, `order_items`, `flyway_schema_history` | Orders + line items |

---

## 8. Run the four backend services

Each service is a regular Spring Boot app. Open **four terminals**, one per service, and run them with Maven.

### Set the JWT secret (one-time)

The four services share a JWT signing secret via the `JWT_SECRET` environment variable. There's a sane default for local development, but you can set your own:

```bash
# In your shell config (~/.zshrc or ~/.bashrc), or just for the current session:
export JWT_SECRET="dev-secret-please-change-at-least-32-chars-long"
```

If you skip this, the services will use the default value baked into `application.yml`. Both work for local dev.

### Terminal 1 — auth-service (port 8081)

```bash
cd /Users/somindrajaiswal/workspace/somi_personal/suru/apidesign-microservices/auth-service
mvn spring-boot:run
```

What you'll see (abridged):

```
o.f.c.i.database.base.BaseDatabaseType   : Database: jdbc:postgresql://localhost:5432/auth_db (PostgreSQL 16.x)
o.f.core.internal.command.DbValidate     : Successfully validated 3 migrations
o.f.c.i.s.JdbcTableSchemaHistory         : Creating Schema History table "public"."flyway_schema_history" ...
o.f.core.internal.command.DbMigrate      : Current version of schema "public": << Empty Schema >>
o.f.core.internal.command.DbMigrate      : Migrating schema "public" to version "1 - init"
o.f.core.internal.command.DbMigrate      : Migrating schema "public" to version "2 - credentials"
o.f.core.internal.command.DbMigrate      : Migrating schema "public" to version "3 - refresh tokens"
o.f.core.internal.command.DbMigrate      : Successfully applied 3 migrations to schema "public"
...
Netty started on port 8081
Started AuthServiceApplication in 4.123 seconds
```

The Flyway lines are your tables being created. After this, `auth_db` will have `credentials`, `refresh_tokens`, and `flyway_schema_history` tables.

Verify in another terminal:
```bash
curl http://localhost:8081/actuator/health
# {"status":"UP","groups":["liveness","readiness"]}
```

### Terminal 2 — user-service (port 8082)

```bash
cd /Users/somindrajaiswal/workspace/somi_personal/suru/apidesign-microservices/user-service
mvn spring-boot:run
```

Verify: `curl http://localhost:8082/actuator/health`

### Terminal 3 — product-service (port 8083)

```bash
cd /Users/somindrajaiswal/workspace/somi_personal/suru/apidesign-microservices/product-service
mvn spring-boot:run
```

Verify: `curl http://localhost:8083/actuator/health`

This service also seeds 5 products in its V2 migration:
```bash
curl http://localhost:8083/products | jq
# {"content":[{"id":1,"name":"Mechanical Keyboard",...}, ...], "page":0, "size":20, "totalElements":5}
```

### Terminal 4 — order-service (port 8084)

```bash
cd /Users/somindrajaiswal/workspace/somi_personal/suru/apidesign-microservices/order-service
mvn spring-boot:run
```

Verify: `curl http://localhost:8084/actuator/health`

### All four running?

```bash
for port in 8081 8082 8083 8084; do
  echo -n "$port: "
  curl -s "http://localhost:$port/actuator/health" | jq -r .status
done
# expect: UP, UP, UP, UP
```

---

## 9. Run the React UI

In a fifth terminal:

```bash
cd /Users/somindrajaiswal/workspace/somi_personal/suru/apidesign-microservices/web

# First time only:
npm install     # downloads ~210 packages, takes ~30s

# Every time:
npm run dev
```

Output:

```
  VITE v5.x.x  ready in 312 ms

  ➜  Local:   http://localhost:5173/
  ➜  Network: use --host to expose
```

Open **http://localhost:5173** in a browser.

You should see the login/register page. The UI knows about all four backend services via env vars in `web/.env`:

```
VITE_AUTH_URL=http://localhost:8081
VITE_USER_URL=http://localhost:8082
VITE_PRODUCT_URL=http://localhost:8083
VITE_ORDER_URL=http://localhost:8084
```

---

## 10. End-to-end demo flow

Now the fun part — exercise the full system.

### Option A — Through the React UI

1. Open **http://localhost:5173**
2. Click **Register**, enter an email + password, submit
3. You're logged in and redirected to **Products**
4. Click a product to view details, **Add to Cart**, repeat
5. Click **Cart** → **Checkout** — creates an order
6. Click **My Orders** to see it
7. Click **Profile** to fill in your name and address (calls user-service `PUT /users/me`)
8. Click **Logout** to clear tokens

### Option B — Through curl (more illustrative for learning)

```bash
# 1. Register a new user (returns access + refresh tokens)
curl -sS -X POST http://localhost:8081/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"email":"alice@example.com","password":"password123"}' | jq

# 2. Login (same response shape — save the access token)
TOK=$(curl -sS -X POST http://localhost:8081/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"alice@example.com","password":"password123"}' | jq -r .accessToken)
echo "Token: $TOK"

# 3. Decode the token to see the claims (optional)
echo "$TOK" | cut -d. -f2 | base64 -d 2>/dev/null | jq

# 4. Create a profile (first-time PUT creates; subsequent PUTs update)
curl -sS -X PUT http://localhost:8082/users/me \
  -H "Authorization: Bearer $TOK" \
  -H 'Content-Type: application/json' \
  -d '{"firstName":"Alice","lastName":"Smith","phone":"+1-555-0101"}' | jq

# 5. Read your profile back
curl -sS http://localhost:8082/users/me -H "Authorization: Bearer $TOK" | jq

# 6. Browse the catalog (public, no token needed)
curl -sS http://localhost:8083/products | jq

# 7. Create an order — order-service calls user-service AND product-service in parallel
curl -sS -X POST http://localhost:8084/orders \
  -H "Authorization: Bearer $TOK" \
  -H 'Content-Type: application/json' \
  -d '{"items":[{"productId":1,"quantity":2},{"productId":2,"quantity":1}]}' | jq

# 8. List your orders
curl -sS "http://localhost:8084/orders/me?page=0&size=20" -H "Authorization: Bearer $TOK" | jq

# 9. Cancel an order (stock gets restored automatically)
curl -sS -X POST http://localhost:8084/orders/1/cancel -H "Authorization: Bearer $TOK" | jq
```

### What just happened under the hood (step 7)

When `order-service` received `POST /orders`, it:

1. Read your JWT, extracted `authUserId` (subject claim)
2. Called `user-service GET /users/me` (forwarded your bearer token) — in parallel with…
3. Called `product-service GET /products/1` and `GET /products/2` — all wrapped in `Mono.zip` for true parallelism
4. Built the order with current prices
5. Saved the order as `PENDING`
6. Called `product-service POST /products/1/decrement-stock` then `POST /products/2/decrement-stock` (sequentially, so failures can be compensated)
7. Marked the order `CONFIRMED`
8. Returned the order

If step 6 had failed for product 2, order-service would have:
- Called `POST /products/1/restore-stock` to put the stock back
- Marked the order `CANCELLED`
- Returned an error

This is the **saga pattern** in miniature — and the entire flow is wrapped with **Resilience4j** circuit breakers + retries (added in Phase 5).

---

## 11. Tour the observability stack

Open **http://localhost:3000** (Grafana, admin/admin or anonymous Admin).

### Pre-provisioned dashboards

In Grafana, click the dashboards icon (left sidebar) → **Dashboards**:

- **JVM (Micrometer)** — heap, GC, threads, HTTP request rate/latency
- **Microservices RED** — Requests/sec, Errors, Duration (P95/P99), circuit-breaker state per service

After running the curl flow above, refresh either dashboard — you should see traffic.

### Find a specific request's trace

Every request gets an `X-Correlation-Id` (your `CorrelationIdWebFilter` issues it) and an OpenTelemetry `traceId` (set by Micrometer Tracing).

1. Make a request: `curl -v http://localhost:8083/products` — look for `X-Correlation-Id` in response headers
2. In Grafana, click **Explore** (compass icon) → datasource **Tempo**
3. Switch query type to **Search** → filter by service `product-service`
4. Click a trace — see the full request span tree
5. In the trace view, click the "Logs for this span" button — it jumps to Loki and shows the log lines from that exact request, across all services that participated

This trace-to-logs correlation is the whole point of distributed tracing. It works because:
- Spring Boot's OTel instrumentation sets `traceId` in MDC
- Your logback config (logstash-logback-encoder) puts `traceId` into every JSON log line
- Promtail ships those JSON logs to Loki, where `traceId` is a queryable label
- Tempo's data source config has a "derived field" rule that turns the `traceId` in logs into a clickable link to Tempo

### Check Prometheus directly

Open **http://localhost:9090**. Try queries:

- `up{job=~".*-service"}` — which services are scraping
- `http_server_requests_seconds_count` — request counters across services
- `resilience4j_circuitbreaker_state` — circuit-breaker state per instance

---

## 12. Cheat sheet of common commands

### Docker

```bash
docker compose up -d                          # start infrastructure (detached)
docker compose ps                             # list running containers
docker compose logs -f postgres               # tail one container's logs
docker compose logs -f --tail=50 grafana
docker compose stop                           # stop everything, keep data
docker compose down                           # stop AND remove containers (keeps the named volume "pgdata")
docker compose down -v                        # ⚠️ stop, remove containers, AND wipe the pgdata volume
docker compose restart postgres               # restart one container
docker system df                              # show disk usage by Docker
```

### Postgres via `psql`

```bash
# Open a psql shell against auth_db:
docker exec -it $(docker compose ps -q postgres) psql -U postgres -d auth_db

# One-off query without entering psql:
docker exec -it $(docker compose ps -q postgres) psql -U postgres -d auth_db \
  -c "SELECT email, roles, enabled FROM credentials;"

# List databases:
docker exec -it $(docker compose ps -q postgres) psql -U postgres -l
```

### Maven

```bash
mvn install -DskipTests                       # build all 6 modules
mvn -pl auth-service spring-boot:run          # run just one module from the parent dir
mvn -pl order-service test                    # run tests for one module (needs Docker)
mvn -pl auth-service clean install -DskipTests
```

### React UI

```bash
cd web
npm install                                   # one-time
npm run dev                                   # dev server with hot reload
npm run build                                 # production build to dist/
npm run preview                               # serve the production build locally
npm run lint                                  # tsc strict-mode check
```

### Full Docker mode (containerize the services too)

```bash
mvn install -DskipTests                       # build the jars first
docker compose up --build                     # build images + run everything
```

### Wipe everything and start over

```bash
docker compose down -v                        # removes containers AND the database volume
docker compose up -d                          # fresh start — Postgres re-runs postgres-init.sql,
                                              # each service re-runs all Flyway migrations on first boot
```

---

## 13. Troubleshooting

### Port already in use

```
Web server failed to start. Port 8081 was already in use.
```

Something else is listening on that port. Find it:

```bash
# macOS/Linux:
lsof -i :8081
# Windows (PowerShell):
Get-NetTCPConnection -LocalPort 8081
```

Kill it (`kill <PID>`) or change the service port in the relevant `application.yml`.

### "Cannot connect to the Docker daemon"

Docker Desktop isn't running. Open it from your Applications folder / Start menu and wait until it's fully started before retrying.

### Postgres health check is stuck on "starting"

```bash
docker compose logs postgres | tail -50
```

Common cause: corrupted data volume from a previous version. Fix:

```bash
docker compose down -v   # ⚠️ deletes ALL local Postgres data
docker compose up -d postgres
```

### Service fails on startup: "FATAL: database 'auth_db' does not exist"

The init script didn't run (this happens if the volume already exists with no databases — e.g., from a partial first boot). Wipe the volume:

```bash
docker compose down -v
docker compose up -d postgres
# Wait ~10s, verify with: docker exec -it $(docker compose ps -q postgres) psql -U postgres -l
```

### Flyway migration failed

```
ERROR: Migration V2__credentials.sql failed
```

Look at the SQL error in the stack trace. Usually one of:
- You modified a migration file AFTER it was already applied (Flyway detects this and refuses to run). Fix: write a new V4, V5, etc. instead of editing applied migrations.
- The schema has manual changes that conflict. Fix: drop the relevant database and let Flyway recreate it, or repair manually with `docker exec ... psql -d auth_db -c "DROP TABLE credentials CASCADE;"` followed by deleting the matching row from `flyway_schema_history`.

### "JWT signature does not match locally computed signature"

The four services don't have the same `JWT_SECRET`. Either set it identically in your shell before starting each service:

```bash
export JWT_SECRET="dev-secret-please-change-at-least-32-chars-long"
```

…or just rely on the default value in `application.yml` and don't set the env var at all.

### React UI: "CORS error" in browser console

The service you're calling isn't allowing the React dev server's origin. Check that `app.cors.allowed-origins` in the service's `application.yml` includes `http://localhost:5173`. Restart the service.

### React UI: "401 Unauthorized" on every request

Your token expired (15 min default). The axios interceptor in `web/src/api/client.ts` should auto-refresh — if it's not, check:
- `refreshToken` is in `localStorage` (DevTools → Application → Local Storage)
- `auth-service` is running
- Try logging out and back in

### "Connection refused" from order-service to user-service

You started order-service before the other services were ready. Stop order-service (Ctrl-C in its terminal) and restart it after the other three show `UP` on `/actuator/health`.

### Docker is eating all my RAM

The observability stack is the heavy bit. If you only want to develop one service and don't need dashboards:

```bash
docker compose up -d postgres
# Skip prometheus/loki/grafana/tempo/promtail entirely
```

You'll lose the dashboards but save ~2GB RAM.

---

## What to do next

You now have a fully working microservices stack with auth, JWT lifecycle, distributed tracing, structured logs, resilience patterns, and a React frontend.

If you're using this for learning:

1. Make a request via curl, then find the trace in Tempo → jump to its logs in Loki. Understanding that correlation is the single most useful observability skill.
2. Open `order-service/src/main/java/com/apidesign/order/service/OrderService.java` and read the `createOrder` method. The `Mono.zip` + `concatMap` + `onErrorResume` pattern is the reactive-saga in miniature.
3. Read the Resilience4j circuit-breaker config in `order-service/src/main/resources/application.yml` and the wrapping logic in `client/ResilientUserServiceClient.java`. Try simulating a failure (stop user-service, watch the breaker open after a few requests).
4. Look at the React `AuthContext.tsx` to see how access tokens stay in memory while refresh tokens persist to localStorage — and how the axios interceptor auto-refreshes on 401.

For pointers to additional things you can add (Spring Modulith, Outbox pattern, GraalVM native image, etc.), see the **Future scope** section in the APIDesign monolith's `README.md`.
