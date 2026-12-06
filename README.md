<p align="center">
  <img src="https://img.shields.io/badge/Java-17-ED8B00?logo=openjdk&logoColor=white" alt="Java 17" />
  <img src="https://img.shields.io/badge/Spring%20Boot-3.5.16-6DB33F?logo=spring-boot&logoColor=white" alt="Spring Boot 3.5.16" />
  <img src="https://img.shields.io/badge/PostgreSQL-16-4169E1?logo=postgresql&logoColor=white" alt="PostgreSQL 16" />
  <img src="https://img.shields.io/badge/Thymeleaf-3-005F0F?logo=thymeleaf&logoColor=white" alt="Thymeleaf 3" />
  <img src="https://img.shields.io/badge/Docker-Compose-2496ED?logo=docker&logoColor=white" alt="Docker Compose" />
  <a href="https://smartmart-09lh.onrender.com"><img src="https://img.shields.io/badge/Live%20Demo-Render-46E3B7?logo=render&logoColor=black" alt="Live Demo" /></a>
</p>

# SmartMart: Integrated Super Shop Management System

**SmartMart** is a full-stack retail operations platform built for single-branch supermarkets in Bangladesh. It integrates barcode-first Point of Sale (POS) checkout, First-Expiry-First-Out (FEFO) batch inventory tracking, supplier procurement lifecycles, financial Profit and Loss reporting, role-based access control (RBAC), and real-time Prometheus/Grafana observability inside a clean Spring Boot Modular Monolith backed by PostgreSQL 16 streaming replication.

Developed for **CSE 3219 (Software Engineering and Project Management)** and **CSE 3220 (SEPM Laboratory)** at [Khulna University of Engineering & Technology (KUET)](https://www.kuet.ac.bd), SmartMart applies production-grade engineering standards: GoF and domain design patterns, ACID transactional integrity, Liquibase versioned migrations, 532 automated tests verified in CI, and continuous deployment on Render and Neon PostgreSQL.

**Live Instance:** [https://smartmart-09lh.onrender.com](https://smartmart-09lh.onrender.com)

---

## Table of Contents

- [Screenshots](#screenshots)
- [Features](#features)
- [Architecture](#architecture)
- [Technology Stack](#technology-stack)
- [Prerequisites](#prerequisites)
- [Quick Start](#quick-start)
- [Demo Data & Credentials](#demo-data--credentials)
- [Configuration Reference](#configuration-reference)
- [Monitoring & Observability](#monitoring--observability)
- [Database Replication](#database-replication)
- [Deployment (Render & Neon)](#deployment-render--neon)
- [Testing](#testing)
- [Project Structure](#project-structure)
- [Design Patterns](#design-patterns)
- [CI/CD Pipeline](#cicd-pipeline)
- [Team](#team)
- [License](#license)

---

## Screenshots

| Executive Store Dashboard | Mixed-Unit POS Cart & Memento Undo |
| :---: | :---: |
| <img src="docs/screenshots/dashboard.png" alt="Store Dashboard" width="100%" /> | <img src="docs/screenshots/pos-cart.png" alt="POS Cart" width="100%" /> |
| **80mm Thermal Receipt (Decorator Pattern)** | **Product Detail & FEFO Stock Batches** |
| <img src="docs/screenshots/invoice.png" alt="Thermal Invoice" width="100%" /> | <img src="docs/screenshots/product-detail.png" alt="Product Detail and Stock Batches" width="100%" /> |
| **Automated Low-Stock & Expiry Alerts** | **Purchase Order State Machine Workflow** |
| <img src="docs/screenshots/alerts.png" alt="Stock and Expiry Alerts" width="100%" /> | <img src="docs/screenshots/purchase-order.png" alt="Purchase Order Detail" width="100%" /> |
| **Net Revenue, COGS & Profit/Loss Report** | **Grafana Sales & Stock Telemetry Dashboard** |
| <img src="docs/screenshots/profit-loss.png" alt="Profit and Loss Report" width="100%" /> | <img src="docs/screenshots/grafana-dashboard.png" alt="Grafana Dashboard" width="100%" /> |

---

## Features

### Point of Sale (POS)
- **Barcode & Weighted Cart:** Scan barcodes for packaged goods (`PIECE`) or enter up to 3 decimal weights (`KG`); inactive products and invalid quantities are refused cleanly.
- **20-Step Cart Undo:** Memento-pattern `CartHistory` tracks edits and lets cashiers revert actions step by step prior to payment.
- **Discounts & Promotions:** Strategy-pattern percentage and flat discounts (`DiscountStrategy`), non-stacking rules, and automatic inclusive Bangladeshi VAT calculation (`BigDecimal`, `HALF_UP`).
- **Multi-Tender Atomic Checkout:** Facade-pattern `CheckoutFacade.completeSale()` selects `CashPayment`, `CardPayment`, or `MobilePayment` via `PaymentMethods` factory and executes payment recording, invoice persistence, COGS cost capture, and FEFO stock deduction inside one ACID transaction.
- **Decorator Thermal Invoices:** Print-ready 80mm receipt rendered via `ReceiptRenderer` (`BasicReceipt` wrapped with `VatBreakdownDecorator`, `FooterNoteDecorator`, and `DuplicateCopyDecorator` on reprints).
- **Held Sales, Register Shifts & Returns:** Park/resume incomplete carts, track cash drawer opening/expected/counted float variances, link store members by phone, and process full or partial customer returns with optional restocking.

### Inventory Management
- **Category Hierarchy:** Unlimited nested categories using the General Hierarchy pattern (`parent_id`), blocking cyclic moves and non-empty deletions.
- **Product Catalogue & CSV Import:** Paginated, searchable catalogue with unique barcodes (`409` on duplicate), per-product low-stock thresholds, and bulk CSV upload (`skip` or `update` policies).
- **FEFO Stock Batches & Adjustments:** Abstraction-Occurrence modeling (`Product` and `StockBatch`) tracking batch cost and expiry dates, deducting soonest-expiry batches first (`SELECT ... FOR UPDATE`), plus audited damage/count stock adjustments.
- **Automated Alerts:** Observer-pattern event listeners (`StockChangedEvent`) automatically raise and resolve `LOW_STOCK` and 7-day `NEAR_EXPIRY` alerts.

### Purchasing & Suppliers
- **Vendor Directory:** Supplier CRUD with search and soft deactivation preserving historical order integrity.
- **Purchase Orders:** State-pattern lifecycle (`Draft -> Submitted -> Partially Received -> Received -> Closed` or `Cancelled`) with partial/full goods receiving directly into `StockBatch` rows.

### User Management, Security & Operations
- **Role-Based Access Control:** Default-deny Spring Security configuration across four roles (`ADMIN`, `MANAGER`, `CASHIER`, `INVENTORY_STAFF`) with `RoleHierarchy`, dynamic per-request role reloading (`FreshRolesFilter`), and HTTP `401`/`403` handling.
- **Authentication & Recovery:** BCrypt strength 12 password hashing, startup administrator seeding via environment variables, token-bucket login rate limiting (`429 Retry-After` after 5 failed attempts per minute), forced first-login password change notices, and single-use SHA-256 password reset links delivered via Brevo's HTTPS API.
- **Staff HR Profiles, Settings & Audit Log:** Role-scoped staff profiles (NID, DOB, phone, address, joining date, photo uploads up to 2 MB), configurable shop settings (BIN, VAT rate, receipt footer), and an immutable audit trail for security events.

### Reporting & Observability
- **Role-Scoped Dashboards & Financial Reports:** Inline SVG 30-day revenue trends, best sellers, daily sales summaries by tender method, operating expenses, closed register shift variance reports, and VAT-exclusive Profit & Loss statements backed by recorded COGS.
- **Actuator, Prometheus & Grafana:** Public health/liveness/readiness probes, HTTP Basic secured `/actuator/prometheus` scraping, custom business counters/timers (`smartmart.sales`, `smartmart.sales.revenue`, `smartmart.checkout.duration`, `smartmart.stock.alerts.open`), pre-provisioned Grafana dashboards, plus a built-in admin `/monitoring` view showing PostgreSQL replication lag.

---

## Architecture

SmartMart uses a **Modular Monolith** organized into seven domain-aligned Spring packages with strict N-tier layering (`web -> service -> domain -> repository`) inside each module and dual PostgreSQL streaming replication underneath:

```text
+-------------------------------------------------------------------+
|                   Web Clients & Barcode Scanners                  |
+---------------------------------+---------------------------------+
                                  | HTTP / Thymeleaf SSR
+---------------------------------v---------------------------------+
|                 Spring Boot 3.5 Application (:8080)               |
|  +-------+ +-----------+ +------------+ +------+ +-------+ +----+ |
|  |  pos  | | inventory | | purchasing | | auth | |reports| |sett| |
|  +-------+ +-----------+ +------------+ +------+ +-------+ +----+ |
|  Modules communicate via public service interfaces & events only  |
|                            common                                 |
|    ReadOnlyRoutingDataSource | LazyConnectionProxy | ApiError     |
+---------------+-----------------------------------+---------------+
                | RW + Critical Reads               | readOnly = true
      +---------v---------+               +---------v---------+
      |   PostgreSQL 16   | -- WAL -->    |   PostgreSQL 16   |
      |   db-primary      | streaming     |   db-replica      |
      |   (:5432)         | repl.         |   (:5433)         |
      +-------------------+               +-------------------+

      +-------------------+               +-------------------+
      | Prometheus :9090  | --- scrape -> |   Grafana :3000   |
      | /actuator/prom    |   HTTP Basic  |   2 Dashboards    |
      +-------------------+               +-------------------+
```

### Module Boundaries
- Modules communicate solely through public service interfaces or Spring `ApplicationEvent`s, never cross-module repositories.
- `spring.jpa.open-in-view` is explicitly set to `false` so read-only queries never pin connections across requests before routing occurs.

---

## Technology Stack

| Layer | Technology |
| :--- | :--- |
| **Language & Build** | Java 17 (Temurin LTS), Maven 3 (Maven Wrapper `./mvnw`) |
| **Framework** | Spring Boot 3.5.16 (Web, Data JPA, Security 6, Validation, Actuator) |
| **Templates & UI** | Thymeleaf 3 with Layout Dialect, Responsive CSS, Vanilla JS |
| **Database & Migrations** | PostgreSQL 16 (Primary + Streaming Standby Replica), Liquibase YAML (28 changelogs, `validate` DDL) |
| **Telemetry & Email** | Micrometer, Prometheus 2.55, Grafana 11, Brevo HTTPS Mail API |
| **Containers & CI** | Docker multi-stage build, Docker Compose, GitHub Actions, Lombok |
| **Testing** | JUnit 5, Mockito, Spring Boot Test (`MockMvc`), Spring Security Test, Awaitility |

---

## Prerequisites

| Tool | Version | Notes |
| :--- | :--- | :--- |
| **JDK** | 17 or newer | Required only if running outside Docker (container uses Eclipse Temurin 17) |
| **Docker Desktop** | Latest | Must be running before `docker compose up` |
| **Git** | 2.x | For cloning and optional `.githooks` Conventional Commit hooks |

> Maven does not need to be installed globally; `./mvnw` (`mvnw.cmd` on Windows) is included.

---

## Quick Start

### 1. Clone and configure

```bash
git clone https://github.com/ami-JANI/smartmart.git
cd smartmart

cp .env.example .env
```

Edit `.env` to set real passwords (`DB_PASSWORD`, `REPLICATION_PASSWORD`, `ADMIN_PASSWORD`). **Never commit `.env`.**

### 2. Run the full stack in Docker (recommended)

```bash
docker compose up -d --build
```

This builds the application and starts `db-primary`, `db-replica`, `app`, `prometheus`, and `grafana`.
Open **[http://localhost:8080](http://localhost:8080)** to sign in.

### 3. Run the application locally against Docker databases

```bash
docker compose up -d db-primary db-replica prometheus grafana
./mvnw spring-boot:run
```

> If port 8080 is occupied on Windows:
> ```bash
> ./mvnw spring-boot:run -Dspring-boot.run.arguments=--server.port=8090
> ```

### 4. Stop containers

```bash
docker compose down        # Preserves database volumes
docker compose down -v     # Resets all volumes for a fresh start
```

---

## Demo Data & Credentials

Set `LIQUIBASE_CONTEXTS=demo` in `.env` to load sample categories, 12 products, FEFO stock batches, suppliers, alerts, 6 members, and historical sales data.

### Login Credentials

| Login | Password | Role | Landing Workspace |
| :--- | :--- | :--- | :--- |
| `admin` | *(your `ADMIN_PASSWORD`)* | Administrator | Full access (User admin, Settings, Audit, Monitoring) |
| `manager@smartmart.example` | `smartmart-demo` | Manager | Store Dashboard, P&L, Expenses, PO Approvals |
| `cashier@smartmart.example` | `smartmart-demo` | Cashier | POS Cart, Checkout, Register Shifts, Returns, Read-only Inventory |
| `stock@smartmart.example` | `smartmart-demo` | Inventory Staff | Categories, Products, CSV Import, Stock Batches, Alerts, Suppliers |
| `demo@smartmart.example` | `smartmart-demo` | Manager + Cashier + Inventory Staff | All operational modules except user/system admin |

### Sample Barcodes & Members

| Barcode | Product | Unit / Behavior |
| :--- | :--- | :--- |
| `2000000000103` | Bath soap 100 g | Piece (low-stock alert active) |
| `2000000000011` | Miniket rice | By weight (`KG` prompt) |
| `2000000000066` | Fresh milk 1 L | Piece (near-expiry alert active) |

Member lookup phone numbers: `01711000101` through `01711000106`.

---

## Configuration Reference

| Variable | Purpose | Default |
| :--- | :--- | :--- |
| `DB_NAME` | PostgreSQL database name | `smartmart` |
| `DB_USER` | PostgreSQL application user | `smartmart` |
| `DB_PASSWORD` | Database password | *(required)* |
| `REPLICATION_USER` | Streaming replication user | `replicator` |
| `REPLICATION_PASSWORD` | Replication password | *(required)* |
| `DB_PRIMARY_URL` | Primary JDBC URL | `jdbc:postgresql://localhost:5432/smartmart` |
| `DB_REPLICA_URL` | Replica JDBC URL (unset falls back to Primary) | `jdbc:postgresql://localhost:5433/smartmart` |
| `PORT` | HTTP server port | `8080` |
| `ADMIN_USERNAME` | Startup built-in admin username | *(blank skips seeding)* |
| `ADMIN_PASSWORD` | Startup built-in admin password | *(blank skips seeding)* |
| `LIQUIBASE_CONTEXTS` | Set to `demo` to seed sample shop data | `none` |
| `METRICS_PASSWORD` | HTTP Basic password for `/actuator/prometheus` | *(blank disables scrape)* |
| `GRAFANA_ADMIN_PASSWORD` | Grafana admin password | `change-me-grafana` |
| `GRAFANA_URL` | External Grafana URL shown in Admin UI | `http://localhost:3000` |
| `APP_URL` | Base URL embedded in password reset emails | `http://localhost:8080` |
| `BREVO_API_KEY` | Brevo HTTPS mail key (empty logs reset link cleanly) | *(blank)* |
| `MAIL_FROM` | Verified Brevo sender email address | *(blank)* |

---

## Monitoring & Observability

| Endpoint / Service | URL | Access Control |
| :--- | :--- | :--- |
| **Admin Telemetry UI** | `http://localhost:8080/monitoring` | `ADMIN` only (shows memory, requests, sales, DB health & replica lag) |
| **Health / Liveness / Readiness** | `http://localhost:8080/actuator/health` | Public summary (`UP`/`DOWN`); `ADMIN` views datasource details |
| **Metrics JSON** | `http://localhost:8080/actuator/metrics` | `ADMIN` only |
| **Prometheus UI** | `http://localhost:9090` | Scrapes `/actuator/prometheus` via HTTP Basic auth (`METRICS_PASSWORD`) |
| **Grafana** | `http://localhost:3000` | Pre-provisioned **Sales and Stock** + **JVM and System** dashboards |

Custom domain meters exported to Micrometer:
- `smartmart.sales` (Counter)
- `smartmart.sales.revenue` (Counter, BDT VAT included)
- `smartmart.checkout.duration` (Timer tagged `completed` / `refused`)
- `smartmart.stock.alerts.open` (Gauge)

---

## Database Replication

| Node | Port | Role | Traffic Routed |
| :--- | :--- | :--- | :--- |
| `db-primary` | `5432` | Read-Write Primary | All writes plus critical consistency reads (login/roles, checkout stock, receipts, register drawers, PO detail) |
| `db-replica` | `5433` | Asynchronous Hot Standby | Read-only lists and analytical queries annotated `@Transactional(readOnly = true)` |

- `ReadOnlyRoutingDataSource` wrapped in `LazyConnectionDataSourceProxy` routes transparently without coupling services to database topology.
- Manual standby failover is supported via PostgreSQL promotion (`SELECT pg_promote();`), repointing URLs, and restarting.

---

## Deployment (Render & Neon)

Production deployment is codified in `render.yaml` and [docs/deployment.md](docs/deployment.md):
- **Web Service:** Render free-tier Docker deployment (`Dockerfile`, Singapore region) with auto-deploy on every merge to `main` and readiness checks against `/actuator/health/readiness`.
- **Database:** Serverless Neon PostgreSQL 16 (`AWS Asia Pacific Singapore`), avoiding Render's 30-day free database expiry; `DB_REPLICA_URL` stays unset so read-only transactions use the managed primary cleanly.
- **512 MB Memory Tuning:** Configured via `JAVA_TOOL_OPTIONS=-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -Xss512k -XX:TieredStopAtLevel=1` with reduced Hikari pools (`5`/`3`).
- **Keep-Awake Health Check:** `.github/workflows/keep-awake.yml` pings `/actuator/health/liveness` every 10 minutes to prevent cold-start sleep on the free web tier.

---

## Testing

```bash
# Start both required PostgreSQL servers
docker compose up -d db-primary db-replica

# Run all 532 unit and integration tests
./mvnw -B verify
```

| Metric | Measured Value |
| :--- | :--- |
| **Total automated tests** | **532** (`0` failures, `0` errors, `0` skipped in CI) |
| **Unit test suite** | **340 tests** across **47 classes** (`*Test.java`, JUnit 5 + Mockito) |
| **Integration test suite** | **192 tests** across **29 classes** (`*Tests.java`, `@SpringBootTest` + `MockMvc` against Primary/Replica Postgres) |
| **Specialized verification** | RBAC `401`/`403` tests, `DataSourceRoutingTests` (`pg_is_in_recovery`), `Awaitility` replication assertions, Basis-Path coverage (`V(G) <= 10`) |

---

## Project Structure

```text
smartmart/
├── .github/workflows/
│   ├── build.yml                  # Starts db-primary & db-replica, executes ./mvnw -B verify
│   ├── commit-messages.yml        # Enforces Conventional Commits on PRs and pushes
│   └── keep-awake.yml             # Scheduled health check keeping Render warm
├── .githooks/                     # Optional local commit-msg hook
├── db/                            # PostgreSQL WAL primary init & replica bootstrap scripts
├── docs/
│   ├── screenshots/               # Application screenshots rendered in README
│   ├── decisions.md               # Architecture Decision Records (ADRs)
│   ├── deployment.md              # Render + Neon + Brevo setup instructions
│   ├── srs/srs-v1.md              # Software Requirements Specification
│   ├── testing/basis-paths.md     # Cyclomatic complexity & CFG basis-path proofs
│   └── uml/                       # PlantUML sources (use-case, class, ERD, sequence, activity)
├── monitoring/
│   ├── grafana/                   # Provisioned JSON dashboards & datasource definitions
│   └── prometheus/                # Prometheus scrape config
├── src/main/java/com/smartmart/
│   ├── SmartMartApplication.java
│   ├── auth/                      # Users, roles, HR profiles, security filter chain, audit log
│   ├── common/                    # Dual DataSource routing, StoreSettings, ApiError advice
│   ├── inventory/                 # Categories, products, CSV import, FEFO batches, alerts, adjustments
│   ├── pos/                       # Cart, checkout facade, discounts, decorators, shifts, returns
│   ├── purchasing/                # Suppliers & PurchaseOrder State Machine
│   ├── reports/                   # Per-role dashboards, daily sales, expenses, P&L
│   └── settings/                  # Shop settings (VAT rate, BIN, receipt footer)
├── src/main/resources/
│   ├── application.yml
│   ├── db/changelog/              # 28 Liquibase YAML migrations & demo data seeds
│   ├── static/                    # CSS & scanner JS helpers
│   └── templates/                 # 50 Thymeleaf views
├── src/test/java/                 # 77 test files (76 test classes + ShopFixture helper)
├── compose.yaml                   # 5-service stack: app, db-primary, db-replica, prometheus, grafana
├── Dockerfile                     # Multi-stage Eclipse Temurin 17 build & runtime
├── render.yaml                    # Render cloud Infrastructure-as-Code Blueprint
└── pom.xml
```

**Repository metrics:** `294` Java source files · `77` test files (`532` tests) · `50` Thymeleaf templates · `28` Liquibase changelogs · `213+` non-merge commits.

---

## Design Patterns

| Pattern | Implementation | Purpose |
| :--- | :--- | :--- |
| **Strategy** | `DiscountStrategy` -> `PercentageDiscount`, `FlatAmountDiscount`; `PaymentMethod` -> `CashPayment`, `CardPayment`, `MobilePayment` | Add discount formulas or payment tenders without editing checkout logic |
| **Facade** | `CheckoutFacade.completeSale()` | Single ACID entry point coordinating validation, payment, FEFO deduction, COGS, and receipt persistence |
| **State** | `PurchaseOrderState` -> `DraftState`, `SubmittedState`, `PartiallyReceivedState`, `ReceivedState`, `ClosedState`, `CancelledState` | Enforces valid transitions and throws `IllegalStateTransitionException` cleanly |
| **Decorator** | `ReceiptRenderer` -> `BasicReceipt` wrapped by `VatBreakdownDecorator`, `FooterNoteDecorator`, `DuplicateCopyDecorator` (via `Receipts`) | Composes optional receipt blocks dynamically without mutating core totals |
| **Factory Method** | `PaymentMethods.forCode()`, `DiscountType.strategyFor()`, `PurchaseOrderState.of()` | Instantiates concrete polymorphic strategies/states from persisted codes |
| **Memento** | `Cart` (Originator), `CartSnapshot` (Memento), `CartHistory` (Caretaker, 20 steps) | Supports single-step cashier cart undo prior to checkout |
| **Observer** | `StockChangedEvent` -> `LowStockAlertListener`, `ExpiryAlertListener` | Decouples stock changes from low-stock and expiry alert checks |
| **Adapter** | `PasswordResetMailer` <- `BrevoPasswordResetMailer` | Abstracts Brevo's HTTPS mail API away from token recovery logic |
| **Singleton** | `StoreSettings`, `ReceiptSettings` (`@ConfigurationProperties` beans) | Shared immutable application-wide store parameters |
| **Builder** | Micrometer `Counter.builder`, `Timer.builder`, `Gauge.builder` | Clean construction of telemetry instruments |
| **Delegation** | `PurchaseOrder` delegates lifecycle calls to current `PurchaseOrderState` | Behavior changes at runtime via composition |
| **Abstraction-Occurrence** | `Product` <-> `StockBatch` | Separates master product pricing from delivery batch cost and expiry dates |
| **General Hierarchy** | `Category` self-referencing `parent` | Nested category tree preventing ancestor cycles |
| **Player-Role** | `User` <-> `Role` (`user_roles`) | Staff hold multiple dynamic roles without subclass hierarchies |
| **Read-Only Interface** | `ShopSettings` vs `ShopSettingsService` | Exposes store configuration read-only to POS and reporting modules |

---

## CI/CD Pipeline

The `main` branch is protected by GitHub Ruleset `#28542069`:
- Direct pushes, force pushes, and deletions are blocked.
- Every change arrives via a pull request requiring **at least 1 approving peer review** and passing CI status checks (`conventional-commits` and `Build`).
- Merging to `main` runs both workflows in `.github/workflows/` (`build.yml` spinning up `db-primary` + `db-replica` to execute `./mvnw -B verify`, and `commit-messages.yml`) and automatically triggers deployment on Render.

---

## Team

**Team Astro**

| Member | Primary Areas |
| :--- | :--- |
| **Rafsan Jani** | Modular architecture, purchasing state machine, checkout & receipt decorators, reporting, shop ops, cloud deployment |
| **MD. Shahriar Hossain Prottoy** | Database Primary/Replica routing, inventory & FEFO batches, stock/expiry alerts, RBAC security, testing & monitoring |
| **MD. Shahariar Emon Saikat** | POS cart & UI layout, thermal invoices, dashboards, daily sales reports, SRS & UML modeling |

---

## License

All rights reserved by the authors.
