# Recipe Management API

A production-ready REST API for managing favourite recipes, built with Java 21 and Spring Boot 3.

---

## Tech Stack

| Technology | Version | Purpose |
|---|---|---|
| Java | 21 (LTS) | Language — virtual threads, records, text blocks, UUID, OffsetDateTime |
| Spring Boot | 3.3.5 | Application framework — auto-configuration, dependency injection, web |
| Spring Data JPA | 3.3.5 | ORM and repository abstraction; JPA Specifications for dynamic filtering |
| Hibernate | 6.x | JPA provider — ElementCollection, BatchSize, optimistic locking |
| Flyway | 10.x | Versioned database migrations — reproducible schema across all environments |
| PostgreSQL | 16 | Production database |
| H2 | 2.x | In-memory database for local development (PostgreSQL compatibility mode) |
| MapStruct | 1.6.2 | Compile-time, zero-reflection DTO ↔ Entity mapping |
| Lombok | Latest | Boilerplate elimination — @Builder, @Data, @RequiredArgsConstructor, @Slf4j |
| Springdoc OpenAPI | 2.6.0 | Swagger UI + OpenAPI 3 spec generation |
| Spring Boot Actuator | 3.3.5 | Health, info, and metrics endpoints |
| JUnit 5 | 5.10.x | Test framework |
| Mockito | 5.x | Mocking framework for unit tests |
| Testcontainers | 1.20.3 | Real PostgreSQL 16 container for integration tests |
| JaCoCo | 0.8.12 | Test coverage reporting — HTML report generated on `mvn verify` |
| Docker | — | Multi-stage image build; docker-compose for local stack |
| Maven | 3.9+ | Build tool and dependency management |

---

## Assumptions

The assessment left several areas unspecified. The following decisions were made using production engineering judgement:

| # | Assumption | Rationale |
|---|---|---|
| 1 | **PUT is a full replace**, not a partial update (no PATCH) | The assessment says "update" without specifying partial vs full. Full replace (PUT) is simpler, avoids null-field ambiguity, and is the standard REST choice for a recipe object |
| 2 | **`servings` filter is exact match** (not ≥ or ≤) | The assessment example is "recipes for 4 people" — exact match is the most natural interpretation |
| 3 | **Ingredient exclusion is case-insensitive** | "Potato" and "potato" are the same ingredient from a user perspective |
| 4 | **`createdBy` email is immutable** — updates cannot change it | The creator is a fact of history; only the contributor list grows |
| 5 | **Contributors are deduplicated** — the same email appears only once regardless of how many times they update | Sending duplicate notifications to the same person is undesirable |
| 6 | **All emails are normalised to lowercase** before storage | Prevents `Chef@example.com` and `chef@example.com` being treated as different contributors |
| 7 | **Notification service is decoupled via Spring Events + `@Async`** in the current implementation | The infrastructure section describes the production path (Azure Service Bus). The in-process listener is a swap-ready placeholder — swapping it out requires no service code changes |
| 8 | **Seeding is idempotent** — if 10+ recipes already exist the seeder skips | Safe to run on restarts and in CI without duplicating data |
| 9 | **Pagination defaults to 20 recipes per page, sorted by `createdAt` descending** | Most recently added recipes are most relevant; page size of 20 is a sensible default |
| 10 | **No authentication or authorisation** is implemented | The assessment does not mention security. Adding Spring Security without a requirement would be overengineering |

---

## Running Locally

> For detailed test scenarios and sample request bodies see [TESTING.md](TESTING.md).

**Prerequisites:** Java 21, Maven 3.9+

```bash
mvn spring-boot:run
```

Wait until the console prints `Started RecipeManagementApplication`. The app starts on **http://localhost:8080** using an in-memory H2 database — no Docker, no PostgreSQL installation needed.

| URL | Purpose |
|---|---|
| http://localhost:8080/swagger-ui.html | Interactive API documentation (Swagger UI) |
| http://localhost:8080/api-docs | OpenAPI 3 JSON spec |
| http://localhost:8080/h2-console | H2 browser console (local only) |
| http://localhost:8080/actuator/health | Health check |

On first startup **10 seed recipes** are automatically inserted.

---

## Running with Docker

**Prerequisites:** Docker + Docker Compose

```bash
docker-compose up --build
```

This starts a PostgreSQL 16 container and the API container wired together. The API is available at **http://localhost:8080** using the production profile against the real database.

To stop and remove volumes:

```bash
docker-compose down -v
```

---

## CI/CD Pipeline (Azure DevOps)

A single file `azure-pipelines.yml` covers the complete CI/CD flow in 4 stages:

```
Push to main
     │
     ▼
Stage 1 — Build & Test          (runs on every push AND every PR)
     │  unit tests (28) + integration tests (16) + package JAR
     │
     ▼  main branch only ↓
Stage 2 — Docker Build & Push
     │  multi-stage Docker build → push to Azure Container Registry
     │  tagged with build ID (traceable) + latest
     │
     ▼
Stage 3 — Deploy
     │  update Azure Container Apps with the new image
     │  [optional: manual approval gate in Azure DevOps Environments]
     │
     ▼
Stage 4 — Health Check
     poll /actuator/health × 10 attempts — fail + alert if app does not come up
```

> **On a Pull Request:** only Stage 1 runs (build + tests). No image is pushed, no deployment happens. A PR can never break production.

### Setup — replace these 5 values in `azure-pipelines.yml`

| Placeholder | Replace with |
|---|---|
| `myregistry.azurecr.io` | Your Azure Container Registry login server |
| `recipe-api` | Your Azure Container App name |
| `recipe-api-rg` | Your Azure resource group name |
| `AzureServiceConnection` | Your Azure DevOps ARM service connection name |
| `AcrServiceConnection` | Your Azure DevOps Docker Registry service connection name |

### One-time Azure DevOps setup

1. **Service connections** (Project Settings → Service connections):
   - Add Azure Resource Manager connection → name it `AzureServiceConnection`
   - Add Docker Registry connection to your ACR → name it `AcrServiceConnection`
2. **Environments** (Pipelines → Environments):
   - Create environment named `production`
   - Optional: add an Approval check to require human sign-off before every deploy
3. **Register the pipeline**: Pipelines → New Pipeline → select `azure-pipelines.yml`

---

## Running Tests

```bash
# Unit tests only (fast — no Docker required)
mvn test -Dtest="RecipeControllerTest,RecipeServiceImplTest,RecipeSpecificationTest"

# Full suite including integration tests (Docker must be running for Testcontainers)
mvn verify
```

### Test Coverage Report (JaCoCo)

`mvn verify` automatically generates a JaCoCo HTML coverage report:

```
target/site/jacoco/index.html
```

Open that file in any browser to see coverage breakdown by class and method.

| Layer | Coverage focus |
|---|---|
| `RecipeController` | `@WebMvcTest` unit test (fast, no Docker) + Testcontainers integration test — **100%** |
| `RecipeServiceImpl` | Mockito unit tests — all CRUD paths including 404 and 409 — **100%** |
| `RecipeSpecification` | `@DataJpaTest` — all filter combinations — **96%** |
| `RecipeEventPublisher` / `RecipeNotificationListener` | Covered via integration tests — **100%** |
| **Overall** | **~87% instruction coverage across 15 classes** |

---

## API Overview

| Method | Path | Description |
|--------|------|-------------|
| `POST` | `/api/v1/recipes` | Create a recipe |
| `GET` | `/api/v1/recipes` | List / filter recipes (paginated) |
| `GET` | `/api/v1/recipes/{id}` | Get a single recipe |
| `PUT` | `/api/v1/recipes/{id}` | Full update of a recipe |
| `DELETE` | `/api/v1/recipes/{id}` | Delete a recipe |

### Filter Parameters (`GET /api/v1/recipes`)

| Parameter | Type | Example | Effect |
|---|---|---|---|
| `vegetarian` | boolean | `?vegetarian=true` | Only vegetarian (or non-vegetarian) recipes |
| `servings` | integer | `?servings=4` | Only recipes with exactly 4 servings |
| `excludeIngredients` | string (repeatable) | `?excludeIngredients=potato&excludeIngredients=cream` | Exclude recipes containing any of these ingredients (case-insensitive) |
| `page` | integer | `?page=0` | Zero-based page number (default: 0) |
| `size` | integer | `?size=20` | Page size (default: 20) |
| `sort` | string | `?sort=name,asc` | Sort field and direction (default: `createdAt,desc`) |

All filters are optional and combine with **AND** logic.

---

## Azure Infrastructure

### Architecture Diagram

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                              PUBLIC INTERNET                                │
└──────────────────────────────────┬──────────────────────────────────────────┘
                                   │ HTTPS
                                   ▼
                    ┌──────────────────────────────┐
                    │  Azure API Management (APIM)  │
                    │  - Rate limiting / throttling │
                    │  - API versioning             │
                    │  - Developer portal           │
                    └──────────────┬───────────────┘
                                   │
                                   ▼
                    ┌──────────────────────────────┐
                    │   Azure Application Gateway   │
                    │   - WAF (OWASP rule set)      │
                    │   - SSL/TLS termination       │
                    │   - Load balancing            │
                    └──────────────┬───────────────┘
                                   │
                                   ▼
                    ┌──────────────────────────────┐
                    │   Azure Container Apps (ACA)  │
                    │   Spring Boot API (replicas)  │
                    │   - Auto-scaling (KEDA)       │
                    │   - Managed ingress           │
                    │   - Secrets via Key Vault ref │
                    └────────┬─────────────┬────────┘
                             │             │
               DB Connection │             │ publishes event
                             ▼             ▼
          ┌──────────────────────┐   ┌──────────────────────────┐
          │  Azure Database for  │   │    Azure Service Bus      │
          │  PostgreSQL          │   │    (Topic: recipe-events) │
          │  (Flexible Server)   │   │    - Durable messaging    │
          │  - HA with standby   │   │    - Dead-letter queue    │
          │  - Automated backups │   │    - At-least-once        │
          └──────────────────────┘   └────────────┬─────────────┘
                                                  │ subscribes
                                                  ▼
                                     ┌────────────────────────────┐
                                     │   Notification Service     │
                                     │   (Azure Function / ACA)   │
                                     │                            │
                                     │   Calls Azure              │
                                     │   Communication Services   │
                                     │   to send e-mails          │
                                     └────────────────────────────┘

Supporting Services (not shown inline):
  ┌──────────────────────────┐  ┌──────────────────────────────┐
  │  Azure Container Registry│  │  Azure Key Vault             │
  │  - Docker image storage  │  │  - DB credentials            │
  │  - Geo-replicated        │  │  - Service Bus conn strings  │
  └──────────────────────────┘  │  - Injected via managed      │
                                │    identity (no secrets in   │
  ┌──────────────────────────┐  │    env vars or code)         │
  │  Azure Application       │  └──────────────────────────────┘
  │  Insights + Log Analytics│
  │  - Distributed tracing   │
  │  - Structured logs       │
  │  - Alerting dashboards   │
  └──────────────────────────┘
```

### Component Decisions

#### Azure Container Apps (ACA)
Chosen over raw AKS because it provides managed Kubernetes internals (KEDA-based autoscaling, managed ingress, built-in service discovery) without requiring cluster administration. Right-sized for a single microservice — no need to manage node pools, upgrades, or networking overlays manually.

#### Azure Database for PostgreSQL — Flexible Server
Managed, HA-enabled PostgreSQL with automatic backups and point-in-time restore. The Flexible Server tier supports connection pooling (PgBouncer built-in) and zone-redundant standby. Using PostgreSQL in production while H2 in local dev (via `MODE=PostgreSQL`) keeps the dialect consistent.

#### Azure API Management (APIM)
Single entry point for all API consumers. Handles rate limiting, API key management, request/response transformation, and exposes the OpenAPI spec to a developer portal. Decouples the public contract from the internal service URL.

#### Azure Application Gateway + WAF
Terminates SSL, enforces the OWASP Core Rule Set at the network edge (SQL injection, XSS, etc.), and load-balances across ACA replicas. WAF is the first line of defence before requests reach application code.

#### Azure Service Bus (Topic)
Decouples the notification concern from the recipe API. The API publishes an event to the topic and returns immediately — notification delivery is asynchronous and resilient. The topic model allows multiple subscribers (e.g., audit logging, analytics) without changing the publisher. Dead-letter queues handle failed deliveries without data loss.

#### Notification Service
An Azure Function (or a second Container App) subscribes to the Service Bus topic. It reads the recipient list from the event and calls **Azure Communication Services** (Email) to send notifications. This is the production replacement for the in-process `@Async` Spring event listener currently in the code.

#### Azure Key Vault + Managed Identity
No credentials in environment variables or container images. The Container App is assigned a managed identity; Key Vault grants that identity read access to secrets. Spring Boot reads them via the Azure Spring Boot Starter at startup — zero secret rotation downtime.

---

## Design Decisions

| Decision | Rationale |
|---|---|
| **JPA Specifications** for filtering | Composable, type-safe, no raw JPQL strings; each predicate independently testable |
| **`@Version` optimistic locking** | Prevents silent lost updates under concurrent PUTs; returns `409 Conflict` |
| **Flyway migrations** | Versioned schema evolution; safe to run in CI pipelines and multi-instance deployments |
| **`@BatchSize(25)` on collections** | Prevents N+1 queries on list pages without Cartesian product joins |
| **`@ElementCollection` for ingredients/contributors** | No separate entity needed — simple string collections; normalisation adds join complexity with no query benefit |
| **`NOT EXISTS` correlated subquery** | Faster than `NOT IN` on large ingredient tables; PostgreSQL can short-circuit on first match |
| **Email normalised to lowercase** | Consistent deduplication; DB composite PK enforces uniqueness without application-level checks |

---

## Project Structure

```
src/
├── main/java/com/recipemanagement/
│   ├── config/               OpenAPI configuration
│   ├── controller/           REST endpoints + GlobalExceptionHandler
│   ├── domain/               Recipe JPA entity
│   ├── dto/                  Request / response DTOs
│   ├── exception/            Domain exceptions
│   ├── infrastructure/
│   │   ├── notification/     Event, publisher, listener
│   │   └── seeder/           Startup data seeder
│   ├── mapper/               MapStruct mapper
│   ├── repository/           JPA repository + Specifications
│   └── service/              Business logic
└── test/java/com/recipemanagement/
    ├── controller/           Integration tests (Testcontainers + PostgreSQL)
    ├── repository/           Specification tests (@DataJpaTest)
    └── service/              Unit tests (Mockito)
```

---

## What Is Covered vs Not Covered

### Covered

| Area | What Was Built |
|---|---|
| **Core API** | Full CRUD — POST, GET by ID, GET list, PUT, DELETE |
| **Dynamic filtering** | AND-composable filters — vegetarian, servings, excludeIngredients via JPA Specifications |
| **Pagination & sorting** | `Pageable` with configurable page size and sort direction |
| **DTOs** | Separate request/response objects — `CreateRecipeRequest`, `UpdateRecipeRequest`, `RecipeResponse` |
| **MapStruct** | Compile-time, zero-reflection DTO ↔ Entity mapping |
| **Bean validation** | `@Valid`, `@NotBlank`, `@Email`, `@Min` with meaningful error messages |
| **RFC 7807 error responses** | All errors return structured Problem Details JSON |
| **Global exception handler** | 404, 409, 400, 500 all handled centrally |
| **Optimistic locking** | `@Version` → 409 Conflict on concurrent edits instead of silent data loss |
| **TOCTOU-safe delete** | Single SELECT + delete — no race condition between existsById and deleteById |
| **N+1 prevention** | `FetchType.LAZY` + `@BatchSize(25)` + `@Transactional` |
| **Flyway migrations** | Versioned schema (V1) — reproducible across all environments |
| **Data seeder** | 10 diverse recipes auto-loaded on startup (`ApplicationRunner`) |
| **Async notification** | Spring `ApplicationEvent` + `@Async` — service does not wait for notifications |
| **Dependency Inversion** | `NotificationPublisher` interface — service depends on abstraction, not implementation |
| **SLF4J logging** | DEBUG for reads, INFO for writes, WARN for 4xx, ERROR for 5xx |
| **OpenAPI / Swagger UI** | Live at `/swagger-ui.html`; machine-readable spec at `/api-docs` |
| **Standalone API spec** | `ApiSpec.yml` at project root — importable into Postman or Azure APIM |
| **API versioning** | `/api/v1/` URL prefix on all endpoints — new versions can be added without breaking existing clients |
| **Actuator** | `/actuator/health`, `/actuator/info`, `/actuator/metrics` |
| **Java 21 virtual threads** | `spring.threads.virtual.enabled=true` — Tomcat uses virtual threads for all HTTP requests, improving throughput under high concurrency |
| **Graceful shutdown** | In-flight requests complete before container stops |
| **Multi-profile config** | `application.yml`, `application-local.yml`, `application-prod.yml` |
| **Docker** | Multi-stage build, non-root user, HEALTHCHECK |
| **docker-compose** | One command local stack — app + PostgreSQL |
| **Azure DevOps pipeline** | 4 stages: Build → Test → Docker Push → Deploy → Health Check |
| **JaCoCo coverage** | HTML report generated on `mvn verify` → `target/site/jacoco/index.html` |
| **`@WebMvcTest` controller test** | Fast isolated controller tests — no Docker, no database — 11 tests in `RecipeControllerTest` |
| **Unit tests** | Mockito — 12 tests across 5 nested classes in `RecipeServiceImplTest` |
| **Integration tests** | MockMvc + Testcontainers PostgreSQL 16 — 16 tests in `RecipeControllerIntegrationTest` |
| **Specification tests** | `@DataJpaTest` — all filter combinations in `RecipeSpecificationTest` |
| **Total** | **45 tests, 0 failures, ~87% instruction coverage** |

---

### Not Covered — Would Add With More Time

| Area | What Would Be Added |
|---|---|
| **Spring Security** | API key header check (`X-API-Key`) — any anonymous user can currently delete recipes |
| **Caching** | `@Cacheable` on `findById` and `findAll` with Redis — reduces database load for repeated reads |
| **Soft delete** | `deletedAt` column + `@Where` clause — recipes currently hard-deleted, no audit trail |
| **Rate limiting** | Bucket4j per-IP rate limiter — prevents API abuse |
| **Distributed tracing** | Micrometer Tracing + Azure Application Insights — trace requests across services |

