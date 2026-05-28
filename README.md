# apidesign-microservices

A four-service reactive microservices stack built on Spring WebFlux + R2DBC + PostgreSQL, with end-to-end JWT auth, declarative HTTP clients, Resilience4j on cross-service calls, and a Loki/Tempo/Prometheus/Grafana observability pipeline. It is a learning project that pairs with the [APIDesign monolith](../APIDesign) and demonstrates the same domain split across independently deployable services.

## Architecture

```
                         +--------+   +---------+   +---------+
              browser -->|  web   |-->|  auth   |   |  user   |
              (5173)     | (Vite) |   |  8081   |   |  8082   |
                         +--------+   +----+----+   +----+----+
                              |            |             |
                              |            v             v
                              |        +-------+    +-------+
                              |        |auth_db|    |user_db|
                              |        +-------+    +-------+
                              |
                              v
                         +---------+      +---------+
                         |  order  |<---->| product |
                         |  8084   |      |  8083   |
                         +----+----+      +----+----+
                              |                |
                              v                v
                         +--------+        +---------+
                         |order_db|        |product_db|
                         +--------+        +---------+

  observability stack (in docker-compose):
    Prometheus (9090) <- /actuator/prometheus from every service
    Loki       (3100) <- Promtail tails Docker logs (label: logging=promtail)
    Tempo      (3200) <- OTLP traces from every service (Micrometer Tracing)
    Grafana    (3000) <- dashboards: JVM Micrometer, Microservices RED
```

## Tech stack

- **Web**: Spring Boot 3.3 WebFlux, Spring 6 `@HttpExchange` declarative clients
- **Persistence**: R2DBC + PostgreSQL 16, Flyway migrations (JDBC-driven)
- **Security**: HS256 JWT, refresh-token rotation with reuse detection (auth-service)
- **Resilience**: Resilience4j circuit breakers + retries on order-service outbound calls
- **Observability**: Micrometer + Prometheus, Micrometer Tracing -> OTLP -> Tempo, structured JSON logs via `logstash-logback-encoder` -> Promtail -> Loki, Grafana dashboards
- **Build**: Maven multi-module, Java 21, Spring Boot layered Docker images
- **Frontend**: React 18 + Vite (under `web/`)

## Quickstart

Prereqs: Docker 24+, Java 21, Maven 3.9+, Node 20+ (only for the React UI).

```
cp .env.example .env
```

Choose one of two modes:

**Hybrid (recommended for iteration).** Run the stack in Docker and the services on the host.

```
docker compose up postgres prometheus loki promtail grafana tempo -d
cd auth-service    && mvn spring-boot:run    # in its own terminal
cd user-service    && mvn spring-boot:run
cd product-service && mvn spring-boot:run
cd order-service   && mvn spring-boot:run
```

**Full Docker.** Build the jars first, then bring everything up.

```
mvn -DskipTests clean install
docker compose up --build -d
```

Verify:

```
curl http://localhost:8081/   # auth-service
curl http://localhost:8082/   # user-service
curl http://localhost:8083/   # product-service
curl http://localhost:8084/   # order-service
```

## Project layout

```
.
├── common-dto/              shared records
├── auth-service/            JWT issuer (8081)
├── user-service/            user profiles (8082)
├── product-service/         catalog + stock (8083)
├── order-service/           orchestrator (8084)
├── web/                     React + Vite UI
├── observability/           Prometheus / Loki / Promtail / Tempo / Grafana config
├── docker-compose.yml
├── pom.xml                  parent POM
└── .env.example
```

## Service map

| Service         | Port | DB         | Responsibility                                    |
| --------------- | ---- | ---------- | ------------------------------------------------- |
| auth-service    | 8081 | auth_db    | Registration, login, refresh-token rotation       |
| user-service    | 8082 | user_db    | User profile CRUD (`/users/me`)                   |
| product-service | 8083 | product_db | Catalog, ADMIN writes, atomic stock mutations     |
| order-service   | 8084 | order_db   | Order orchestration with Resilience4j + Mono.zip  |

## Demo flow

```bash
# 1) register + login
curl -sS -X POST http://localhost:8081/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"email":"alice@example.com","password":"password123"}'

TOK=$(curl -sS -X POST http://localhost:8081/auth/login \
  -H 'Content-Type: application/json' \
  -d '{"email":"alice@example.com","password":"password123"}' | jq -r .accessToken)

# 2) browse products
curl -sS http://localhost:8083/products | jq

# 3) ensure profile exists
curl -sS -X PUT http://localhost:8082/users/me \
  -H "Authorization: Bearer $TOK" -H 'Content-Type: application/json' \
  -d '{"firstName":"Alice","lastName":"Smith"}'

# 4) place an order
curl -sS -X POST http://localhost:8084/orders \
  -H "Authorization: Bearer $TOK" -H 'Content-Type: application/json' \
  -d '{"items":[{"productId":1,"quantity":2},{"productId":2,"quantity":1}]}'

# 5) list my orders
curl -sS "http://localhost:8084/orders/me?page=0&size=20" -H "Authorization: Bearer $TOK"
```

React UI: <http://localhost:5173> (run `npm install && npm run dev` in `web/`).

## Observability

- **Grafana**: <http://localhost:3000> — login `admin` / `admin`. Pre-provisioned datasources: Prometheus, Loki, Tempo. Pre-provisioned dashboards: **JVM (Micrometer)** and **Microservices RED** (rate / errors / duration + Resilience4j circuit-breaker state).
- **Find a trace**: in Grafana Explore -> Loki, search for `{logging="promtail"} |= "ORD-"` -> click a line -> the `TraceID` derived field links straight into Tempo.
- **Prometheus**: <http://localhost:9090>
- **Tempo**: <http://localhost:3200>
- **Loki**: <http://localhost:3100>

## What you'll learn here

- WebFlux + R2DBC end-to-end (controllers, repositories, transactions on a reactive driver)
- Spring 6 declarative HTTP clients with `@HttpExchange` over reactive `WebClient`
- Composing parallel reactive calls with `Mono.zip` and propagating context (auth header, correlation id) through `ExchangeFilterFunction`s
- Refresh-token rotation with family-wide revocation on reuse
- Reactive Resilience4j (`CircuitBreakerOperator` / `RetryOperator`) — and why mutating endpoints don't get retries
- Distributed tracing with Micrometer Tracing -> OTLP -> Tempo, including trace/span ids in the log MDC
- Structured JSON logs via `logstash-logback-encoder` shipped through Promtail into Loki
- Spring Boot layered Docker images for cache-friendly builds

## Configuration

Settings come from `application.yml` (defaults), `application-docker.yml` (in-container overrides), and environment variables. See `.env.example`.

| Variable      | Default                                              | Notes                                  |
| ------------- | ---------------------------------------------------- | -------------------------------------- |
| `JWT_SECRET`  | `dev-secret-please-change-at-least-32-chars-long`    | HS256 secret shared by all 4 services  |
| `DB_HOST`     | `localhost` (default) / `postgres` (docker profile)  | Postgres host                          |
| `DB_USER`     | `postgres`                                           |                                        |
| `DB_PASSWORD` | `postgres`                                           |                                        |

The `docker` Spring profile is activated automatically in containerized runs (set by the Dockerfile). Without it, defaults target localhost.

## Troubleshooting

- **Port already in use**: `lsof -i :8081-8084,5432,3000,9090,3100,3200` then kill the offender. Don't have two services on the same port.
- **Docker not running**: `docker compose up` will fail with a clear connection error — start Docker Desktop / the daemon and retry.
- **Flyway migration drift**: if you change a checked-in migration after it already ran, Flyway will refuse to start. Drop the database (`docker compose down -v`, then `up -d postgres`) and let migrations re-apply.
- **JWT 401 across services**: all four services must read the same `JWT_SECRET`. If you only exported it in one terminal, the others mint/verify with the dev default. Use `.env` and `set -a; source .env; set +a`.
- **CORS error from the React UI**: `app.cors.allowed-origins` includes `:5173` and `:3000` by default; if you run Vite on a different port, add it (or pass `app.cors.allowed-origins` as an env var).

Longer setup walkthroughs live in `GETTING_STARTED.md` (written separately).
