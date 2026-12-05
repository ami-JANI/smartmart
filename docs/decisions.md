# Design Decisions

Design decisions about the SmartMart system, newest first. Each entry gives the date, the decision, and why (GUIDELINES.md section 10).

## 2026-12-05: Receipt sections built with the Decorator pattern

**Decision.** The part of the receipt under the items is built by a `ReceiptRenderer` chain (GUIDELINES.md section 5.7). `BasicReceipt` prints the totals every receipt has. `VatBreakdownDecorator` adds the VAT included in the total and its rate, `FooterNoteDecorator` adds the shop's note from the settings page, and `DuplicateCopyDecorator` marks a receipt opened again after the sale with "*** DUPLICATE COPY ***". `Receipts` wraps only the decorators that apply: no VAT line when the VAT is 0, no note when the footer is blank, and the duplicate mark on every visit except the one straight after checkout.

**Why.** Receipts need optional sections in any combination, which is the requirement GUIDELINES.md gives for the Decorator. A new section is a new decorator; `BasicReceipt` and the template do not change. The duplicate mark stops a reprint being handed over as proof of a second purchase, and the VAT line shows customers the VAT that prices already include.

**Alternatives considered.** More `th:if` blocks in pos/invoice.html: every new section would edit the template and the conditions would grow. A loyalty points section: members do not earn points yet, so it would print nothing.

## 2026-12-04: Shop operations: returns, adjustments, shifts, held sales, payments, expenses, audit log and settings

**Decision.**

- **Audit log** (SCRUM-75). Logins, failed logins, user changes, settings changes, returns, stock adjustments, register closes and expenses are written to `audit_log` through an `AuditEvent` (Observer). Only the administrator sees `/audit`.
- **Shop settings** (SCRUM-68). The store name, address, phone, email, VAT number (BIN), VAT rate and receipt footer are edited by the administrator at `/settings` and kept in a one-row `shop_settings` table. Until they are saved, the old environment values are used. The cart and receipt read them through the read-only `ShopSettings` interface.
- **Card and mobile banking payments** (SCRUM-73). Two more payment strategies beside cash. They take the exact total and a reference of 4 to 40 characters (the card slip or bKash/Nagad transaction id). No payment gateway is called. One sale is paid one way; split payments are not built.
- **Cost of goods sold.** Each sale line stores what its stock cost, taken from the batches it was deducted from. Lines sold before this change were given the average batch cost of their product.
- **Customer returns** (SCRUM-69). A return is made against an invoice, for up to what was sold less what already came back. The refund is the line's share of the sale total, so a sale discount is returned in proportion. Returned goods can go back on the shelf as a new batch at their original cost, or be written off. Refunds are paid in cash.
- **Stock adjustments and counts** (SCRUM-70). Damaged, expired, lost, found, or a stock count that sets the shelf quantity. Removals take the soonest-expiring batches first, expired ones included; additions make a new batch at the latest cost.
- **Held sales** (SCRUM-72). A cashier can park the cart (products, quantities, discount and member) and resume it later at the then-current prices. Held sales reserve no stock.
- **Register shifts** (SCRUM-71). A cashier opens a shift with the cash in the drawer and closes it with the counted cash. Expected cash = opening cash + the cashier's cash sales − their refunds during the shift. Selling does not require an open shift. Managers see closed shifts at `/reports/register`.
- **Expenses and profit and loss** (SCRUM-74). Managers record rent, salaries, utilities and other expenses. `/reports/profit-loss` shows net revenue, cost of goods, gross profit and net profit for a date range, all without VAT. Goods bought from suppliers are not expenses; they are counted as cost of goods when sold.

**Why.** Comparing SmartMart with a commercial POS demo (Sunshine IT) showed these as the everyday shop tasks still missing. Jani asked for all of them together with a settings page.

**Alternatives considered.** A payment gateway for cards and bKash: needs merchant accounts the project does not have. Blocking sales until a shift is open: rejected so a forgotten shift cannot stop the till. Storing a P&L table: rejected because every figure can be worked out from sales, returns and expenses when the report is asked for.

## 2026-12-04: Staff accounts by email, created only by the administrator, with HR profiles

**Decision.**

- Staff log in with their own email address. Shared, role-named logins such as `manager` or `cashier` are gone. The email is stored as the user's username, so a new email is a new login.
- The administrator is the one built-in account from `ADMIN_USERNAME` and keeps logging in with that username. Its username and role cannot change, it cannot be deactivated, and no one else can be given the Admin role. Only the administrator creates accounts.
- A new account gets an email, one or more of Manager, Cashier and Inventory staff, and a starting password that the administrator hands over in person (passwords are never emailed, GUIDELINES.md section 7). Until the user changes the password or chooses to keep it, every page asks them to. A password the administrator resets later is a starting password again.
- Every staff member has a profile: photo, full name, NID, date of birth, phone, address and joining date. All are optional, so an account can exist before the paperwork does. Checks: NID of 10, 13 or 17 digits and unique; at least 18 years old on the shop's calendar (Asia/Dhaka); joined after birth. A photo is a JPEG, PNG or WebP of at most 2 MB, with the type read from the file's first bytes.
- Who sees which profile: the administrator sees all; a manager sees their own and every cashier's and inventory staff member's; a cashier or inventory staff member sees only their own. Managers do not see each other. Only the administrator edits profiles.
- Photos are kept in the database, in their own table.

**Why.** The team wants one login per person, so actions can be traced to a person and accounts can be closed one by one. With one branch, every cashier and inventory staff member works under the managers, so "staff under a manager" needs no reporting-line field. Keeping the administrator single and fixed matches how a small shop runs and removes the "last administrator" problem. Render's free disk is wiped on every deploy, so photos on disk would be lost; the database keeps them, and a separate table keeps lists from loading image bytes.

**Alternatives considered.** A "reports to" field so each manager sees only their own team: more than one branch needs it, one branch does not. Forcing a password change at first login: the team asked that users may keep the starting password. Storing photos on disk or in a cloud bucket: lost on Render's free plan, or a new service to set up. Letting staff edit their own profile: not asked for, and HR details should come from the administrator.

## 2026-12-03: Password reset by email through Brevo's HTTPS API

**Decision.** Users who forget their password reset it themselves (FR-AUTH-9). Administrators can save an optional, unique email address on each user. "Forgot password?" on the login page emails a link with a random 256-bit token; the database keeps only its SHA-256 hash. The link works once, for 30 minutes. The page answers the same way for every account. The email is sent through Brevo's transactional email API over HTTPS, called with Spring's `RestClient`, with the key in `BREVO_API_KEY`. Without a key the link is written to the log, which is how local runs and the tests work. Links start with `APP_URL`, not the request's host.

**Why.** Render's free plan blocks outbound SMTP (ports 25, 465 and 587), so `spring-boot-starter-mail` with Gmail cannot send from the deployment, while HTTPS on port 443 is allowed. Brevo's free plan sends 300 emails a day and needs only one verified sender address, not a domain. `RestClient` is part of Spring Web, so no library is added. Hashing the token means a copy of the database cannot be used to take over accounts; building links from a set address stops a forged `Host` header from sending a user's token to another site.

**Alternatives considered.** SMTP with `spring-boot-starter-mail`: blocked on Render's free plan and needs a new dependency. Resend: needs a domain the team owns before it can mail anyone else. Administrator-only resets with no email: no outside service, but users must find an administrator, which is what was asked to change.

## 2026-12-02: Importing products from a CSV file

**Decision.** Inventory staff (and administrators) can add many products at once by uploading a UTF-8 CSV file on `/products/import`. Columns are found by header name: `name`, `barcode`, `category`, `price` are required; `sale_unit`, `low_stock_threshold` and `active` are optional. The category is given by its full path, for example `Grocery > Rice`, and must already exist. Each value is checked with the same rules as the product form. The whole file is one transaction: if any row has a problem, nothing is saved and every problem is listed by line and column. Products are matched by barcode; the person uploading chooses whether a row whose barcode already exists is skipped (the default) or updates that product. A barcode repeated inside the file is a problem. At most 2000 rows per file.

**Why.** Entering a new shop's catalogue one form at a time is slow. All-or-nothing keeps the catalogue from ending up half imported, and a corrected file can simply be uploaded again. The barcode is the product's only unique key, so it is the match key; there is no SKU.

**Alternatives considered.** Saving the good rows and skipping the bad ones: faster for the user, but leaves the catalogue partly imported and harder to fix. Creating missing categories automatically: a typo would silently create a wrong category. A CSV library: the format needed is small and GUIDELINES.md asks for team agreement before adding one.

## 2026-12-02: Deploy on Render with one Neon database

**Decision.** The deployed copy of SmartMart runs on Render's free tier as one Docker web service (`render.yaml`), with a free PostgreSQL database on Neon. There is no replica in the deployment: when `DB_REPLICA_URL` is unset, the replica pool connects to the primary's database, so read-only transactions still go through the routing data source but reach the same server. The application listens on `PORT` (default 8080). The Java heap is capped at 70% of the 512 MB instance, and the two connection pools are made smaller. Steps are in `docs/deployment.md`.

**Why.** The course needs the application to be reachable online, and the team has no budget. Render's free tier builds straight from the Dockerfile and gives HTTPS. Neon's free database does not expire; Render's free PostgreSQL is deleted after 30 days. Neither offers a free streaming replica.

**Trade-offs we accept.** The deployment shows the routing code but not replication: there is no second copy of the data and no read scaling online. The two-server setup is still what `compose.yaml` runs locally and in CI, and is what the deployment diagram shows for a real shop. The free service sleeps after 15 minutes idle, so the first visit after that takes about a minute.

**Alternatives considered.** A replica on a second free Neon project with logical replication: more to set up and keep in sync, and the free tier limits it. Render's free PostgreSQL: expires after 30 days. A paid host: no budget.

## 2026-11-27: Monitoring with Actuator, Prometheus and Grafana

**Decision.**

- Spring Boot Actuator exposes health, info, metrics and the Prometheus format (SCRUM-59, SCRUM-60). `/actuator/health` and its liveness and readiness groups are public but show only UP or DOWN; administrators also see the details. `/actuator/metrics` is for administrators.
- The default `db` health check is replaced by `primaryDatabase` and `replicaDatabase`, which ask each server directly and report whether it is in recovery and, on the replica, how many seconds it lags. Readiness needs both, because reads go to the replica.
- `/actuator/prometheus` has its own security chain with HTTP Basic for one scraper account, `prometheus`, whose password is `METRICS_PASSWORD`. Shop figures such as revenue stay private, and Prometheus does not need a user account. Without the password, the endpoint is closed.
- Business metrics: `smartmart.sales` (completed sales), `smartmart.sales.revenue` (taka, VAT included), `smartmart.checkout.duration` (tagged completed or refused) and the gauge `smartmart.stock.alerts.open`. The counters start from 0 on every restart; the dashboards use `increase()`, which handles that.
- Prometheus and Grafana run in Compose, with pinned image versions. Grafana's data source and both dashboards (`monitoring/grafana`) are provisioned from files, so they are the same on every machine and are changed in Git, not in the Grafana UI.
- Administrators get a Monitoring link to Grafana and a System health card (SCRUM-62). The link's address is `GRAFANA_URL`.

**Why.** The team planned monitoring as epic SCRUM-58. Emon built SCRUM-59 and SCRUM-60 together with his SCRUM-61 and SCRUM-62, so the whole chain could be tested end to end.

**Alternatives considered.** A separate management port for Actuator: rejected because administrators could then not open the health details with their normal login. Leaving `/actuator/prometheus` public: rejected because it shows revenue.

## 2026-11-25: A dashboard for every role, and a demo login with every role

**Decision.**

- Every role opens `/dashboard`, but it shows only what that role's work covers. Cashiers see today's sales, the member count and this month's best sellers by quantity, without amounts. Inventory staff see stock alerts and the inventory status. Administrators see the number of user accounts. Managers see everything, as before. A user with several roles sees every part those roles cover.
- The demo data adds a `demo` login that holds all four roles, so the team can click through every page without logging out. It exists only with `LIQUIBASE_CONTEXTS=demo`.

**Why.** The team wanted the dashboard for everyone, but shop-wide revenue and member spending are manager information (GUIDELINES.md section 7), so each role gets its own view of the same page.

**Alternatives considered.** The full dashboard for every role: rejected because cashiers and stock staff would see revenue and member spending.

## 2026-11-25: Purchase orders

**Decision.**

- SCRUM-36 was taken off hold on 25 Nov 2026 and built. Its acceptance criteria are now FR-PUR-4 to FR-PUR-8 in the SRS.
- Purchase orders use the State pattern of GUIDELINES.md section 5.6. Each status is a class; `PurchaseOrderState`'s default methods refuse every action, and each state overrides only the ones it allows. An illegal action is a 409 with "A <status> purchase order cannot be <action>".
- A **Partially received** order can also be **closed**, not only a Received one. Otherwise an order whose supplier never sends the rest could never be finished, because it cannot be cancelled once goods have arrived.
- Receiving adds one stock batch per line received, through `StockBatchService.add`, at the line's unit cost. The batch number and expiry date are entered at receiving, because they are only known when the goods arrive.
- Every action locks the order row on the primary (`SELECT ... FOR UPDATE`) before asking its state, so two people receiving the same order at once take turns and cannot over-receive.
- A line keeps only the product id, as `sale_lines` does, because the product belongs to the inventory module. Names are looked up through `ProductService` when an order is shown.
- Only a Draft takes new lines. Editing or removing lines of a draft is not built; a wrong draft is cancelled and raised again.
- The pages (list, form, receiving) are SCRUM-54, at `/purchase-orders`. Inventory staff raise drafts and receive goods; managers submit (approve), cancel and close (GUIDELINES.md section 7). Both may view orders. The new-order form shows five empty rows and an "Add more rows" button, so it works without JavaScript.

**Why.** The team needs the Purchasing module for the course, and GUIDELINES.md already fixed the state machine; the open points were only the ones above.

**Alternatives considered.** Closing only from Received, as GUIDELINES.md lists the states: rejected for the reason above. Recording deliveries as their own table (`goods_receipts`): not needed yet, because each delivery's batches already record what arrived and when.

## 2026-11-23: Daily sales report

**Decision.**

- Managers get a daily report at `/reports/daily` (SCRUM-37, SCRUM-55). A day runs midnight to midnight in the store's time zone. It reads the replica and shows when it was generated.
- **Gross** is the sum of sale subtotals. **Net** is what customers paid: gross less discounts and promotion savings. Prices include VAT, so net includes the VAT, which is shown on its own line. Promotion savings are 0 until promotions are built.
- The per-product amounts are line totals before the sale-wide discount, so they add up to gross. A sale discount is not split across products.
- `ReportFactory` (GUIDELINES.md section 5.3) is not added yet, because there is only one report and nothing to choose between. It comes with the second report type.

**Why.** Emon's page (SCRUM-55) had clear acceptance criteria and all the data was already recorded, so the small service behind it was built with the page.

**Alternatives considered.** Net excluding VAT: rejected because shelf prices and the invoice total include VAT, so the manager can compare net with the cash taken.

## 2026-11-17: Members by phone and a manager dashboard

**Decision.**

- Customers can be registered as **members** by name and phone number (`customers` table, phone unique, stored as digits). The cashier can add a member to a sale by phone; the sale records `customer_id`, which is optional. Adding a member is not an undo step.
- Managers get a **dashboard** (`/dashboard`): today's sales, this month so far against the same days of last month, a 30-day chart, the five best sellers, the five best members, the products selling less than in the same days of last month, and the live stock status of every product.
- The dashboard reads the replica. The reports module uses only the pos `SalesStatistics` service and the inventory `ProductService` and `AlertService`, never their repositories (GUIDELINES.md section 3.4). The chart is drawn as inline SVG, with no chart library.

**Why.** The team asked for a dashboard that shows monthly sales, best products, best customers, sales drops and stock in one place. "Best customers" needs sales to know their customer, so a minimal membership by phone was taken in early, although the README lists loyalty as a stretch goal. Comparing month-to-date with the same days of last month keeps a half-finished month from looking like a drop.

**Not included.** Loyalty points, member discounts and editing or removing members are not built.

## 2026-11-17: First discounts and cash sale without promotions or manager screens

**Decision.**

- SCRUM-30 and SCRUM-31 are built in Sprint 3 for percentage and flat discounts and cash payment only. Buy-X-get-Y promotions (FR-POS-7) stay on hold, so promotion savings are 0 and the picked discount applies to the whole subtotal.
- Until a story covers manager screens for discounts (SRS Q1), discounts are added as Liquibase changesets (`seed-discounts.yaml`). A discount is valid from its start date to its end date, both included.
- A completed sale is stored as `sales`, `sale_lines` and `payments`. The sale row is also the invoice; its number is formed from the id (`INV-000042`). Lines keep the price the product was sold at.
- `CheckoutFacade.completeSale` runs the sale in one read-write transaction and clears the cart only after the commit, so a failed sale leaves the cart as it was (FR-POS-10).

**Why.** The Sprint 3 goal is a cash sale end to end. Percentage and flat discounts were already built as strategies, and the SRS suggested a Liquibase data file for v1 managers. Promotions need the manager screens and would raise SCRUM-30 to about 5 points (SRS Q3), so they wait.

**Alternatives considered.** A separate `invoices` table: rejected for v1 because it would copy every figure the sale already holds. Clearing the cart inside the transaction: rejected because a failed commit would lose the cart.

## 2026-11-09: Near-expiry alerts default to 7 days before batch expiry

**Decision.** Batches that expire within a configurable window (store setting `near-expiry-days-default`, default 7 days) trigger a `NEAR_EXPIRY` alert. Already-expired batches are excluded from sales (FR-POS-11) and flagged on the batch list, but near-expiry alerts warn inventory staff and managers before batches expire so goods can be discounted, promoted or returned.

**Why.** Answers SRS Q2. Fast-moving fresh products and packaged foods in a single-branch supermarket need enough lead time (about a week) for staff to take action before the product reaches its expiry date.

**Alternatives considered.** Setting near-expiry days per category or per product: rejected for v1 as overly complex for initial inventory management (simplicity first, GUIDELINES.md section 2).

## 2026-11-01: Prices include VAT at one store-wide rate

**Decision.** Selling prices are entered and shown with VAT included. One VAT rate applies to the whole store and is kept in the store settings (GUIDELINES.md section 5.4). The invoice shows how much of the total is VAT. Products have no VAT rate of their own.

**Why.** Supermarkets in Bangladesh label shelf prices with VAT included, so the price the cashier charges matches the shelf. One rate keeps checkout and the invoice simple for a single branch.

**Alternatives considered.** A VAT rate per product, added on top at checkout: closer to the tax rules for mixed goods, but more fields to maintain and a total that differs from the shelf price. Leaving VAT out: rejected because the invoice should show it.

## 2026-11-01: Products are sold by piece or by weight

**Decision.** Each product has a sale unit: `PIECE` or `KG`. Piece quantities are whole numbers of at least 1. Weighed quantities are in kilograms with up to 3 decimal places and must be greater than 0. The price is per piece or per kilogram. The cashier types the weight; scale hardware is out of scope.

**Why.** A supermarket sells loose rice, vegetables and meat by weight. GUIDELINES.md section 8.1 already allows `NUMERIC` quantities for weighed goods.

**Alternatives considered.** Pieces only: simpler, but weighed goods would need fake pack sizes.

## 2026-11-01: Low-stock threshold per product with a store default

**Decision.** A product may have its own low-stock threshold. If it has none, the store-wide default from the store settings applies. A product is low on stock when its total quantity across all batches is at or below its threshold.

**Why.** Fast-moving goods need a higher threshold than slow ones, but setting one for every product is tedious, so a default covers the rest.

**Alternatives considered.** One global threshold (too coarse) or a required threshold on every product (too much data entry).

## 2026-11-01: Discounts and buy-X-get-Y promotions

**Decision.**

- Two kinds of price reduction exist in the first release:
  - **Discounts**: a percentage or a flat amount off the sale.
  - **Promotions**: buy X get Y free on one product, for example buy 2 get 1 free. The free units are the same product.
- Only managers create, change or end discounts and promotions. Cashiers cannot type their own amounts.
- A promotion applies automatically. For every X units paid, the next Y units of that product are free. The cashier scans every unit the customer takes, including the free ones, so stock stays correct.
- A product with an active promotion gets no other discount.
- The cashier may apply at most one discount to a sale. It reduces only the total of the lines that are not on promotion.
- A discount is never negative and never larger than the total it applies to.

**Why.** This is the team's rule: a promoted product's reward is the free item, not a second price cut. One discount per sale is simple to explain to customers and to test. Managers own discounts so cashiers cannot give away money (GUIDELINES.md section 7).

**Effect on the plan.** Buy-X-get-Y is new work for SCRUM-30, and nobody yet owns the manager screens for creating discounts and promotions. Both are noted in the SRS open issues.

**Alternatives considered.** Discounts stacking one after another, or the system choosing the best of several: rejected as harder to explain and test.

## 2026-10-31: Two database servers, primary and replica

**Decision.** SmartMart uses two PostgreSQL servers. The primary takes every write. A replica, kept up to date by asynchronous streaming replication, serves read-only queries: reports, dashboards, sales history and product search. The application routes each transaction with a Spring `AbstractRoutingDataSource`: `@Transactional(readOnly = true)` goes to the replica, everything else to the primary. If the primary fails, the replica is promoted by hand and the application is pointed at it. Details are in GUIDELINES.md section 8.2; `compose.yaml` runs the setup locally.

**Why.** The team requires more than one database. Two servers give:

- **Availability:** a copy of the data on a second server, which can take over if the primary crashes.
- **Read scaling:** heavy report queries do not slow down the POS checkout on the primary.
- **Course coverage:** it shows replication, consistency trade-offs (L11) and a richer deployment diagram.

**Trade-offs we accept.**

- **Replication lag.** The replica can be a little behind, so a report may miss the last second or so of sales. Reads that must see a write just made (checkout stock checks, the receipt after a sale, login and roles, purchase order state checks) stay on the primary.
- **Possible loss of the last few seconds of writes.** With asynchronous replication, the primary confirms a commit before the replica has it. If the primary crashes, those writes are lost when the replica is promoted, and the affected sales are re-entered from receipts.
- **More to run.** Two containers, a replication user, a replication slot to watch, and a manual failover procedure.

**Alternatives considered.**

- **One database (the previous plan).** Simpler, but rejected because the team requires more than one database.
- **Synchronous replication.** No committed write is lost, but every sale waits for the replica, and if the replica is down the primary stops accepting writes. Rejected for a single branch.
- **Automatic failover (Patroni, repmgr, pgpool).** Out of scope; future work.
- **Separate databases per module.** That is a step toward microservices, which GUIDELINES.md section 3.1 rules out.
