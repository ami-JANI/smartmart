# SmartMart Software Requirements Specification, v1

| | |
| --- | --- |
| Version | 1.0 (draft for team review) |
| Date | 2026-11-01 |
| Covers | User management (Auth), Inventory, Point of sale (POS), Suppliers, Purchase orders |
| Jira | SCRUM-18 |

## 1. Introduction

### 1.1 Purpose

This document states what SmartMart must do for its first three modules and for suppliers and purchase orders, so that each Jira story has testable acceptance criteria. It is the reference for design, testing and the sprint demos. Supplier returns and Reporting are specified in a later version.

### 1.2 Scope

SmartMart is a management system for **one supermarket branch** (README). Version 1 of this SRS covers:

- **User management:** login, roles and user administration.
- **Inventory:** categories, products, stock batches with expiry dates, low-stock thresholds.
- **Point of sale:** cart, discounts and promotions, cash payment, invoice, stock deduction.
- **Suppliers:** the supplier records that purchase orders will use.
- **Purchase orders:** ordering from a supplier, approval, and receiving the goods into stock (added 25 Nov 2026 for SCRUM-36).

Out of scope for v1: supplier returns, reports and dashboard (later SRS versions); multi-branch features; payment gateways; scale and scanner hardware drivers; the stretch goals in the README.

### 1.3 Definitions

| Term | Meaning |
| --- | --- |
| Batch | One delivery of a product, with its own quantity, cost and expiry date (`StockBatch`) |
| FEFO | First-expiry-first-out: stock is taken from the batch that expires soonest |
| Sale unit | How a product is sold: `PIECE` (whole units) or `KG` (weight) |
| Discount | A manager-defined percentage or flat amount off a sale |
| Promotion | A manager-defined "buy X get Y free" offer on one product |
| Primary / replica | The read-write database server and its read-only streaming copy (GUIDELINES.md section 8.2) |
| BDT | Bangladeshi taka, the store currency |

### 1.4 References

- [README.md](../../README.md): scope, roles, modules
- [GUIDELINES.md](../../GUIDELINES.md): stack, architecture, patterns, security, data, testing
- [docs/decisions.md](../decisions.md): decisions behind sections 3.2 and 3.3
- [docs/plan/jira-scrum-plan.md](../plan/jira-scrum-plan.md): sprint plan and Jira keys

## 2. Overall description

### 2.1 Users

| Role | Main work | Uses |
| --- | --- | --- |
| Administrator | The one built-in account; creates staff accounts, gives roles and keeps staff profiles | User management, staff profiles |
| Manager | Reviews stock and expiry; defines discounts and promotions; approves purchase orders | Inventory views, discounts, promotions, purchase orders |
| Cashier | Runs checkout | POS |
| Inventory staff | Maintains categories, products, stock batches and suppliers; raises purchase orders and receives the goods | Inventory, Suppliers, purchase orders |

A user can hold more than one role, but only the built-in administrator holds the Administrator role. Access rules are in FR-AUTH-5.

### 2.2 Operating environment

- A Spring Boot 3 web application with server-rendered Thymeleaf pages, used in a desktop browser at the till and in the back office.
- Two PostgreSQL 16 servers: a primary for writes and a streaming replica for read-only queries (GUIDELINES.md section 8.2).
- Runs locally with Docker Compose.

### 2.3 Constraints

- The technology stack is fixed by GUIDELINES.md section 2.
- Money is stored as `NUMERIC(12,2)` and handled as `BigDecimal`, in BDT.
- Store settings (store name, VAT rate, currency, receipt header, default low-stock threshold) are read at startup and do not change while the application runs (GUIDELINES.md section 5.4).

### 2.4 Assumptions

- A barcode scanner acts as a keyboard: it types the barcode and presses Enter. No scanner driver is needed.
- Weighed goods are weighed on a separate scale, and the cashier types the weight.
- Payment is cash only in v1; other methods are stretch goals.

## 3. Functional requirements

Each requirement has an ID, a statement and acceptance criteria (AC). The Jira column links it to the story that delivers it.

### 3.1 User management (AUTH)

| ID | Requirement | Jira |
| --- | --- | --- |
| FR-AUTH-1 | A staff member logs in with their email and password; the administrator with their username. | SCRUM-17, SCRUM-67 |
| FR-AUTH-2 | A logged-in user can log out. | SCRUM-17 |
| FR-AUTH-3 | The first administrator account is created at startup from environment variables. | SCRUM-17 |
| FR-AUTH-4 | Passwords are stored only as BCrypt hashes. | SCRUM-17 |
| FR-AUTH-5 | Every page and endpoint is restricted by role; anything not allowed is denied. | SCRUM-20 |
| FR-AUTH-6 | The administrator can create, edit and deactivate staff accounts. | SCRUM-21, SCRUM-67 |
| FR-AUTH-7 | The administrator can give a staff member one or more of Manager, Cashier and Inventory staff. | SCRUM-21, SCRUM-67 |
| FR-AUTH-8 | Repeated failed logins are temporarily blocked. | SCRUM-22 (later sprint) |
| FR-AUTH-9 | A user who forgot their password can set a new one through a link emailed to them. | none yet |
| FR-AUTH-10 | Each staff member has a profile (photo, full name, NID, date of birth, phone, address, joining date), seen according to role. | SCRUM-67 |
| FR-AUTH-11 | A user can change their own password, and is asked to change or keep a starting password the administrator set. | SCRUM-67 |

**Acceptance criteria**

- **FR-AUTH-1**
  - Correct email (any letter case) and password: the user reaches the home page for their role. The administrator types their username instead of an email.
  - Wrong password or unknown login: the same message "Invalid email or password" appears, so the system does not reveal which one was wrong.
  - A deactivated user cannot log in.
  - Login and role loading read from the primary, so a role change applies at the next login.
- **FR-AUTH-2**
  - After logout, opening any protected page leads to the login page.
- **FR-AUTH-3**
  - With an empty database, starting the application creates one Administrator from `ADMIN_USERNAME` and `ADMIN_PASSWORD`.
  - If that user already exists, startup does not change it.
- **FR-AUTH-4**
  - The `users` table holds a BCrypt hash with strength 12 or more; the plain password appears nowhere in the database or logs.
- **FR-AUTH-5**
  - Access follows this table; every other combination is refused.

    | Role | Allowed |
    | --- | --- |
    | Administrator | User and role management, every staff profile |
    | Manager | Stock and expiry views, discounts and promotions, profiles of cashiers and inventory staff |
    | Cashier | POS checkout, own sales, own profile |
    | Inventory staff | Categories, products, stock batches, suppliers, own profile |

  - Not logged in: **401** for an API call, redirect to login for a page.
  - Logged in with the wrong role: **403** and a "not allowed" page.
- **FR-AUTH-6**
  - Only the administrator creates accounts; there is no self-registration.
  - Email is required for staff, at most 120 characters, and is the login. Creating an account with an email another user has fails with "Another user already has this email" (**409** for the API).
  - The starting password is at least 8 characters.
  - Deactivating a user keeps their sales history.
  - The administrator account cannot be deactivated, and its username cannot change.
- **FR-AUTH-7**
  - A staff member must have at least one role.
  - The Administrator role cannot be given to anyone; only the built-in administrator holds it, and its role cannot change.
- **FR-AUTH-8**
  - After 5 failed attempts within one minute for the same username and IP address, further attempts get **429** with a `Retry-After` header until the minute has passed.
- **FR-AUTH-9**
  - An administrator can save an optional email address for a user, at most 120 characters, unique across users.
  - The login page links to a "Forgot password" page that takes a username or email address.
  - The page gives the same answer whether or not the account exists, has an email, or is active, and only an active user with an email gets a link.
  - A link works once and expires 30 minutes after it is sent. Using it spends every other open link for that user.
  - A user gets at most one link every two minutes.
  - The new password meets the FR-AUTH-6 rules and is typed twice.
  - Only a hash of the link's token is stored.
- **FR-AUTH-10**
  - Every field but the full name is optional. The NID has 10, 13 or 17 digits and belongs to one staff member. A staff member is at least 18 years old, and joined after their date of birth.
  - A photo is a JPEG, PNG or WebP image of at most 2 MB; any other file is refused.
  - The administrator sees and edits every profile. A manager sees their own profile and those of every cashier and inventory staff member, but not other managers'. A cashier or inventory staff member sees only their own. Any other profile or photo gets **403**.
  - The administrator account has no profile.
- **FR-AUTH-11**
  - A new account, or one whose password the administrator changed, shows a notice on every page until the user changes the password or chooses to keep it.
  - Changing the password needs the current one; the new one meets the FR-AUTH-6 rules and is typed twice.

### 3.2 Inventory (INV)

| ID | Requirement | Jira |
| --- | --- | --- |
| FR-INV-1 | Inventory staff manage a tree of categories. | SCRUM-23 |
| FR-INV-2 | Inventory staff add and edit products. | SCRUM-24 |
| FR-INV-3 | Every product has a unique barcode. | SCRUM-24 |
| FR-INV-4 | Products can be listed, searched and filtered. | SCRUM-24 |
| FR-INV-5 | Each product is sold by piece or by weight. | SCRUM-24 |
| FR-INV-6 | Inventory staff record stock batches with an expiry date. | SCRUM-25 |
| FR-INV-7 | The system shows each product's total stock. | SCRUM-25 |
| FR-INV-8 | Each product has a low-stock threshold, its own or the store default. | SCRUM-24, SCRUM-34 |
| FR-INV-9 | The system warns about low stock and batches close to expiry. | SCRUM-34 (later sprint) |

**Product fields**

| Field | Rule |
| --- | --- |
| Name | Required, 1 to 120 characters |
| Barcode | Required, unique, 4 to 20 digits |
| Category | Required, an existing category |
| Sale unit | Required: `PIECE` or `KG` |
| Selling price | Required, greater than 0, BDT with 2 decimals, VAT included, per piece or per kg |
| Low-stock threshold | Optional; a quantity in the product's sale unit, 0 or more |
| Active | Yes or no; inactive products cannot be sold |

**Acceptance criteria**

- **FR-INV-1**
  - A category has a name (required, unique among its siblings) and an optional parent, for example Grocery → Rice → Miniket.
  - Moving a category under itself or under one of its own descendants is refused.
  - A category that has products or child categories cannot be deleted.
- **FR-INV-2**
  - Every field rule in the product fields table is checked; each broken rule shows a message next to its field (**400** for the API).
  - Changing a price affects only sales made afterwards.
- **FR-INV-3**
  - Saving a product with a barcode another product already has fails with "Barcode already in use" (**409**).
- **FR-INV-4**
  - The list is paged (default 20 per page), sortable by name or price, and filterable by category, by name or barcode text, and by low stock.
  - The list reads from the replica, so a product saved a moment ago may take up to a second to appear.
- **FR-INV-5**
  - `PIECE` quantities are whole numbers.
  - `KG` quantities have at most 3 decimal places.
  - Any other quantity is refused with a message.
- **FR-INV-6**
  - A batch belongs to one product and has a batch number, quantity (greater than 0, in the product's sale unit), unit cost (BDT, 0 or more) and expiry date.
  - The expiry date may be empty only for goods that do not expire.
  - The batch does not copy the product's name or price.
- **FR-INV-7**
  - Total stock is the sum of all batch quantities for the product.
  - No batch quantity can go below 0.
  - The product page lists batches with quantity and expiry, soonest expiry first.
- **FR-INV-8**
  - If the product has a threshold, it is used; otherwise the store default from settings is used.
  - A product is low on stock when its total stock is at or below the threshold that applies.
- **FR-INV-9**
  - Detailed in a later SRS version. The low-stock rule is FR-INV-8; "close to expiry" needs a number of days, which is open question Q2.

### 3.3 Point of sale (POS)

| ID | Requirement | Jira |
| --- | --- | --- |
| FR-POS-1 | The cashier adds a product to the cart by barcode. | SCRUM-28 |
| FR-POS-2 | The cashier enters the weight for a weighed product. | SCRUM-28 |
| FR-POS-3 | The cashier changes a line's quantity or removes a line. | SCRUM-28 |
| FR-POS-4 | The cashier undoes the last cart change. | SCRUM-29 |
| FR-POS-5 | The cart shows line totals, discount, total and the VAT included. | SCRUM-28, SCRUM-30 |
| FR-POS-6 | Managers define discounts and buy-X-get-Y promotions. | Not planned yet (Q1) |
| FR-POS-7 | Promotions apply automatically to their product. | SCRUM-30 |
| FR-POS-8 | The cashier applies at most one discount to a sale. | SCRUM-30 |
| FR-POS-9 | The cashier takes cash and the system shows the change due. | SCRUM-31 |
| FR-POS-10 | Completing a sale records payment, invoice and stock deduction together. | SCRUM-31 |
| FR-POS-11 | Stock is deducted first-expiry-first-out. | SCRUM-31 |
| FR-POS-12 | A sale that needs more stock than exists is refused. | SCRUM-31 |
| FR-POS-13 | The invoice is shown straight after the sale. | SCRUM-32 |

**Acceptance criteria**

- **FR-POS-1**
  - Scanning or typing a known barcode of an active `PIECE` product adds 1 unit; scanning it again increases that line by 1.
  - An unknown barcode, or an inactive product, shows "Product not found" and changes nothing.
- **FR-POS-2**
  - Scanning a `KG` product asks for the weight. A weight of 0, a negative weight or more than 3 decimals is refused.
  - The line total is price per kg × weight, rounded to 2 decimals.
- **FR-POS-3**
  - A `PIECE` quantity must be at least 1; setting it lower is refused.
  - Removing a line takes it out of the cart.
- **FR-POS-4**
  - Undo reverses the last add, quantity change, removal or applied discount, one step at a time.
  - At least the last 20 changes can be undone.
  - After the sale completes, the undo history is cleared.
- **FR-POS-5**
  - Line total = unit price × quantity, rounded half-up to 2 decimals.
  - Subtotal = sum of line totals.
  - Total = subtotal − promotion savings − discount.
  - VAT included = total × rate ÷ (100 + rate), rounded half-up to 2 decimals, with the rate from store settings.
- **FR-POS-6**
  - A discount has a name, a type (percentage or flat), a value, and start and end dates.
    - A percentage is greater than 0 and at most 100.
    - A flat amount is greater than 0.
  - A promotion has a product (sale unit `PIECE`), X ≥ 1, Y ≥ 1, and start and end dates.
  - Only managers can create, change or end them.
  - A product can have at most one active promotion at a time.
- **FR-POS-7**
  - While a promotion is active, for every X + Y units of its product in the cart, Y units are free; the free units show as a separate line at 0.
  - Example, buy 2 get 1: 3 units → pay for 2; 5 units → pay for 4; 6 units → pay for 4.
  - The cashier scans every unit the customer takes, free ones included, so all of them are deducted from stock.
- **FR-POS-8**
  - The cashier can pick one active discount from a list. Cashiers cannot type their own amount.
  - The discount applies only to the lines that are not on a promotion (FR-POS-7). A promoted product never gets an extra discount.
  - Choosing another discount replaces the first one.
  - The discount is never negative and never more than the total of the lines it applies to.
    - Example: 10% on 500.00 is 50.00.
    - Example: a flat 100.00 on 60.00 of eligible lines is 60.00.
- **FR-POS-9**
  - Cash received must be at least the total; otherwise the sale cannot be completed.
  - Change due = cash received − total.
- **FR-POS-10**
  - One action completes the sale. The payment record, the invoice and every stock deduction are saved together, or none of them is.
  - A failure leaves the cart as it was, so the cashier can try again.
- **FR-POS-11**
  - Each line's quantity is taken from the product's batches in order of expiry date, soonest first; batches without an expiry date come last.
  - Expired batches are skipped.
  - If one batch is not enough, the rest comes from the next batch.
- **FR-POS-12**
  - If any line needs more than the product's unexpired stock, the sale is refused (**409**) with "Not enough stock for <product>", and nothing is saved.
- **FR-POS-13**
  - The invoice shows:
    - store name and receipt header from settings
    - invoice number and date and time of the sale
    - cashier name
    - each line with quantity, unit price and line total, with free promotion units marked
    - promotion savings, the discount, the total and the VAT included
    - cash received and change due
  - It is read from the primary, so it is complete straight after the sale.
  - It has a print-friendly layout.

### 3.4 Purchasing (PUR)

| ID | Requirement | Jira |
| --- | --- | --- |
| FR-PUR-1 | Inventory staff add and edit suppliers. | SCRUM-35 |
| FR-PUR-2 | Suppliers can be listed and searched. | SCRUM-35 |
| FR-PUR-3 | A supplier no longer used can be deactivated, and is kept for its history. | SCRUM-35 |
| FR-PUR-4 | Inventory staff raise a purchase order as a draft. | SCRUM-36 |
| FR-PUR-5 | A manager submits (approves) a draft, or cancels a draft or submitted order. | SCRUM-36 |
| FR-PUR-6 | Inventory staff receive goods against a submitted order, in one delivery or several. Each received line becomes a stock batch. | SCRUM-36 |
| FR-PUR-7 | A manager closes an order once nothing more will arrive. | SCRUM-36 |
| FR-PUR-8 | Purchase orders can be listed by status. | SCRUM-36 |

**Supplier fields**

| Field | Rule |
| --- | --- |
| Name | Required, 1 to 120 characters, unique |
| Contact person | Optional, up to 100 characters |
| Phone | Required, 6 to 20 characters: digits, spaces, + and - |
| Email | Optional, a valid address, up to 120 characters |
| Address | Optional, up to 255 characters |
| Active | Yes or no; new suppliers are active |

**Acceptance criteria**

- **FR-PUR-1**
  - Every field rule in the supplier fields table is checked; each broken rule shows a message next to its field.
  - Saving a supplier with a name another supplier already has fails with "Supplier name already in use".
- **FR-PUR-2**
  - The list is sorted by name and paged (default 20 per page).
  - Search matches part of the name, contact person or phone, ignoring case.
  - The list reads from the replica, so a supplier saved a moment ago may take up to a second to appear.
- **FR-PUR-3**
  - Suppliers are not deleted. An inactive supplier stays in the list, marked as inactive, and can be made active again.
  - Purchase orders (SCRUM-36) can only be raised against active suppliers.

**Purchase order states**


| Status | Submit | Receive | Cancel | Close |
| --- | --- | --- | --- | --- |
| Draft | Submitted | no | Cancelled | no |
| Submitted | no | Partially received or Received | Cancelled | no |
| Partially received | no | Partially received or Received | no | Closed |
| Received | no | no | no | Closed |
| Closed | no | no | no | no |
| Cancelled | no | no | no | no |

**Purchase order lines**

| Field | Rule |
| --- | --- |
| Product | Required, an active product; each product at most once per order |
| Quantity | Required, more than 0; a whole number for products sold by piece, at most 3 decimal places for products sold by kg |
| Unit cost | Required, 0 or more, in taka with 2 decimal places |

**Acceptance criteria**

- **FR-PUR-4**
  - An order has a supplier, an optional note of up to 255 characters, and at least one line. A new order is a Draft.
  - An inactive supplier is refused with "Choose an active supplier". An inactive product is refused with "<product> is not active".
  - Every rule in the purchase order lines table is checked; a product listed twice is refused.
  - The order total is the sum of quantity × unit cost over its lines.
- **FR-PUR-5**
  - Only the actions marked in the states table are allowed. Any other action is refused with "A <status> purchase order cannot be <action>", for example "A received purchase order cannot be cancelled", and the order is unchanged.
- **FR-PUR-6**
  - For each line the person enters the quantity that arrived (blank or 0 for none), a batch number, and an expiry date if the goods expire.
  - A quantity more than what is still outstanding on the line is refused, and nothing from that delivery is saved.
  - Each received line adds a stock batch for its product, at the line's unit cost, so the stock and the stock alerts update at once (FR-INV-6, FR-INV-8).
  - When every line is fully received the order becomes Received; otherwise it becomes Partially received.
  - The delivery, the order and the new batches are saved in one transaction. Two people receiving the same order at the same time cannot together receive more than was ordered.
- **FR-PUR-7**
  - A Received order can be closed. A Partially received order can also be closed when the supplier will not send the rest; the outstanding quantities are then never received.
- **FR-PUR-8**
  - The list shows each order's number, supplier, status, date and total, newest first, filtered by status if one is chosen. It reads from the replica.
  - One order's page reads from the primary, so it always shows the latest status before the next action.

## 4. Non-functional requirements

| ID | Requirement |
| --- | --- |
| NFR-1 Security | BCrypt passwords (FR-AUTH-4); role checks on every page and endpoint (FR-AUTH-5); input validated on every request; secrets come only from environment variables; no stack traces or SQL in error responses (GUIDELINES.md sections 6 and 7). |
| NFR-2 Performance | With 10,000 products and 1,000 sales in the database, on a developer laptop: adding an item to the cart responds within 1 second, and completing a sale within 2 seconds. |
| NFR-3 Data integrity | Money uses `BigDecimal` and `NUMERIC(12,2)`; stock never goes negative; a sale is one transaction (FR-POS-10). |
| NFR-4 Availability | If the primary fails, the replica can be promoted by hand as in GUIDELINES.md section 8.2. Up to the last few seconds of sales may need to be re-entered from receipts. |
| NFR-5 Consistency | Lists and searches may run up to about a second behind; checkout, the invoice, login and roles always read current data from the primary. |
| NFR-6 Usability | The checkout can be done with the keyboard and scanner only. Every error message says what to fix. |
| NFR-7 Maintainability | Layered modules and the design patterns in GUIDELINES.md sections 3 and 5; no method above cyclomatic complexity 10; basis path tests for discount calculation, checkout and stock deduction (section 9). |
| NFR-8 Portability | The whole system starts with `docker compose up` on Windows, macOS or Linux. |

## 5. Traceability to Jira

| Jira | Requirements |
| --- | --- |
| SCRUM-17 Login | FR-AUTH-1 to 4 |
| SCRUM-20 Access by role | FR-AUTH-5 |
| SCRUM-21 User admin | FR-AUTH-6, 7 |
| SCRUM-22 Login lockout | FR-AUTH-8 |
| SCRUM-67 Staff accounts and profiles | FR-AUTH-1, 6, 7, 10, 11 |
| SCRUM-23 Category tree | FR-INV-1 |
| SCRUM-24 Products | FR-INV-2 to 5, 8 |
| SCRUM-25 Stock batches | FR-INV-6, 7 |
| SCRUM-28 Cart | FR-POS-1 to 3, 5 |
| SCRUM-29 Undo | FR-POS-4 |
| SCRUM-30 Discounts | FR-POS-5, 7, 8 |
| SCRUM-31 Checkout | FR-POS-9 to 12 |
| SCRUM-32 Invoice | FR-POS-13 |
| SCRUM-34 Stock alerts | FR-INV-8, 9 |
| SCRUM-35 Suppliers | FR-PUR-1 to 3 |
| SCRUM-36 Purchase orders | FR-PUR-4 to 8 |
| none yet | FR-POS-6 |

## 6. Open issues

| # | Issue | Proposal |
| --- | --- | --- |
| Q1 | No Jira story covers the manager screens for creating discounts and promotions (FR-POS-6), but checkout needs them. | Add a story to the Point of sale epic for Sprint 3, or let managers seed them through a Liquibase data file in v1. |
| Q2 | How many days before expiry counts as "close to expiry" (FR-INV-9)? | A store-wide setting, default 7 days. |
| Q3 | Buy-X-get-Y adds work to SCRUM-30, which was estimated at 3 points for percentage and flat discounts only. | Re-estimate SCRUM-30 with Jani; likely 5 points. |
| Q4 | Can a cashier cancel a completed sale, or is that a customer return (a stretch goal)? | Not in v1; a mistaken sale is handled as a manager adjustment later. |
| Q5 | Does `ADMIN_USERNAME` / `ADMIN_PASSWORD` need adding to `.env.example`? | Yes, as part of SCRUM-17. |
