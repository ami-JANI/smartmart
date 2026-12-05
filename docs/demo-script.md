# Demo Script

A 15-minute walkthrough of SmartMart for the course evaluation. It follows the rubric in order, so every criterion is shown once, live. One person drives; the other two take turns explaining.

## Before the demo (10 minutes ahead)

1. Open <https://smartmart-09lh.onrender.com>. The **Keep the demo awake** workflow pings it every 10 minutes, so it should open at once. If it shows Render's loading page, run that workflow from the Actions tab, or wait about 90 seconds.
2. Open these tabs: the live app, the GitHub repository, the latest green **Build** run in Actions, *Settings → Rules → Protect main*, a merged pull request with an approval (for example #19), and the Render dashboard's **Events** list.
3. Locally, run `docker compose up -d` in the project folder so Docker, the replica, Prometheus and Grafana can be shown too.
4. Keep a barcode list at hand: `2000000000103` (Bath soap, low stock), `2000000000011` (Miniket rice, sold by kg), `2000000000066` (Fresh milk, near expiry). Member phones: `01711000101` to `01711000106`.

## 1. Deployment and the app running (2 minutes)

- Show the live URL and the Render dashboard: the service is built from the `Dockerfile` (`render.yaml`), and each merge to `main` appears in **Events** as a new deploy.
- Log in as `manager@smartmart.example` (password `smartmart-demo`). The **Dashboard** shows today's sales against last month, the 30-day trend and the best sellers.

## 2. Role-based access (2 minutes)

- Log out and log in as `cashier@smartmart.example`. The menu shows only the POS, returns, held sales and read-only stock.
- Type `/users` into the address bar: the cashier gets the **403** page. Every URL is mapped to a role in `SecurityConfig`, and anything not listed is denied.
- Mention BCrypt (strength 12), the login lockout after repeated failures and forgot password by email.

## 3. Point of sale and design patterns (4 minutes)

Stay logged in as the cashier.

1. Scan `2000000000103` twice and `2000000000011` with a weight. Press **Undo**: the last change is reverted (**Memento**: `CartSnapshot`, `CartHistory`).
2. Add member `01711000101` and pick a discount (**Strategy**: `PercentageDiscount`, `FlatAmountDiscount`).
3. Pay by card with any reference. Checkout is one call to `CheckoutFacade.completeSale()` (**Facade**), which asks `PaymentMethods` for the card strategy by its code (**Factory Method** and **Strategy**).
4. The receipt prints. It shows the VAT line and the footer note. Press **New sale**, open the same invoice again from the browser history: it now says **DUPLICATE COPY** (**Decorator**: `BasicReceipt` wrapped by `VatBreakdownDecorator`, `FooterNoteDecorator`, `DuplicateCopyDecorator`).
5. Log in as `stock@smartmart.example` and open **Alerts**: the soap's low-stock alert came from the sale through `StockChangedEvent` (**Observer**).
6. Log in as `demo@smartmart.example`, which has the manager and inventory staff roles. Open **Purchase orders**, create one, submit it and receive it into stock; then show that a cancelled order cannot be received (**State**: `PurchaseOrderState`).
7. Show the pattern table in the README and the class diagram (`docs/uml/class-diagram.puml`) to point at the code behind each step.

## 4. Git workflow and CI/CD (3 minutes)

- Show the **Protect main** ruleset: pull request required, one approval, no force push or deletion, the commit message check required.
- Open a merged pull request: a teammate approved it and the **Build** and **Commit messages** checks passed before the merge.
- Open the **Build** run: it starts the primary and replica PostgreSQL from `compose.yaml` and runs `./mvnw verify`, unit and integration tests together.
- Point at Render's deploy that followed the merge: automatic deployment.

## 5. Tests, Docker and database (2 minutes)

- Run one test class live, for example `./mvnw test -Dtest=ReceiptsTests` (a unit test without Spring), and name an integration test such as `CheckoutPageTests` (real PostgreSQL, MockMvc).
- `docker compose ps`: app, primary, replica, Prometheus and Grafana, all healthy. Writes go to the primary and read-only transactions to the replica (`ReadOnlyRoutingDataSource`).
- Show the ERD (`docs/uml/erd.puml`): products and their stock batches, sales and sale lines, purchase orders, users and roles.

## 6. Monitoring (1 minute)

- Live, as the administrator: the **Monitoring** page shows the health of the app and database, memory, requests and sales.
- Locally: Grafana at <http://localhost:3000> with the **SmartMart: JVM and system** and **SmartMart: sales and stock** dashboards, fed by Prometheus from `/actuator/prometheus`.

## 7. Wrap-up (1 minute)

The README covers setup, configuration, deployment and patterns; `docs/` holds the SRS, UML, plan, test design and decisions. Questions.

## If something goes wrong

| Problem | What to do |
| --- | --- |
| The live site is asleep | Run **Keep the demo awake** from the Actions tab, or show the local copy on <http://localhost:8080> while it wakes |
| No internet | Use the local `docker compose` copy for every step; show the GitHub and Render screens from screenshots |
| A demo login was changed | Log in as the administrator and reset that user's password on **Users** |
