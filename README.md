# Transaction Aggregator + Balance Overview

This repository is mirrored from Treatwell's internal GitLab.
Changes made on GitHub are overwritten by the next mirror update.

A simplified monorepo containing a Spring Boot backend and React frontend for managing and displaying supplier transactions.

## Project Structure

```
interview-challenge/
├── backend/          # Spring Boot 3, Java 21, H2 in-memory DB
└── frontend/         # React 18, TypeScript, Vite, TanStack Query
```

## Prerequisites

- **Java 21** (or later)
- **Maven 3.9+**
- **Node.js 18+** and **npm 9+**

## Getting Started

### Backend

```bash
cd backend
./mvnw spring-boot:run
# Or if you have Maven installed:
mvn spring-boot:run
```

The API starts at `http://localhost:8080`. The H2 console is available at `http://localhost:8080/h2-console` (JDBC URL: `jdbc:h2:mem:transactions`).

### Frontend

```bash
cd frontend
npm install
npm run dev
```

The app starts at `http://localhost:5173`. API requests are proxied to the backend.

## API Endpoints

### List Transactions

```
GET /api/suppliers/{supplierId}/transactions
```

Query parameters:

| Parameter  | Type                                | Description                |
|------------|-------------------------------------|----------------------------|
| `type`     | `ORDER\|PAYIN\|PAYOUT\|OTHER`       | Filter by transaction type |
| `status`   | `COMPLETED\|CANCELLED\|FAILED\|...` | Filter by status           |
| `fromDate` | `YYYY-MM-DD`                        | Start date filter          |
| `toDate`   | `YYYY-MM-DD`                        | End date filter            |

Example:
```bash
curl http://localhost:8080/api/suppliers/1001/transactions
curl http://localhost:8080/api/suppliers/1001/transactions?type=ORDER
```

### Webhook (Upsert Transaction)

```
POST /api/webhooks/transactions
```

Accepts a JSON body to create or update a transaction.

Example:
```bash
curl -X POST http://localhost:8080/api/webhooks/transactions \
  -H 'Content-Type: application/json' \
  -d '{
    "transactionType": "ORDER",
    "supplierId": 1001,
    "sourceId": "1",
    "referenceId": "99999",
    "reference": "ORD-99999",
    "description": "Test Booking",
    "status": "COMPLETED",
    "currency": "EUR",
    "amount": 42.00,
    "netAmount": 35.70,
    "feeAmount": 6.30,
    "taxAmount": 0.00,
    "paymentMethod": "CARD",
    "fulfilmentDate": "2024-03-20",
    "payAtVenue": false,
    "newCustomer": true
  }'
```

## Seed Data

The backend comes pre-loaded with ~30 transactions for `supplierId = 1001`, including a mix of orders, payins, payouts, and other transaction types spread across the last 30 days.

---

## The Challenge

This is a take-home coding exercise. There are **four tasks** to complete.

---

### Task 1 — Paginated Transaction Loading

The transaction list currently returns **all** results in a single response. This won't scale.

**Requirements**

- The backend must return at most **10 transactions per response**.
- The client must be able to request additional transactions beyond the first 10.
- The solution must work with the existing filters and ordering.
- The frontend must let the user access the full result set.

**Choose the approach you think fits best and be ready to explain your reasoning in the follow-up interview.**

---

### Task 2 — Find and Fix the Bug

There is a **logical bug** in the codebase. It was introduced deliberately and is related to how the webhook upsert works.

**Clues**

- A `sourceId` is scoped to the originating system for a given transaction type (e.g., an order management system issues ORDER source IDs; a remittance system issues PAYOUT source IDs).

---

### Task 3 — Tests
The codebase has no tests. Add tests where you think they add the most value.

**Guidance**

- Focus on the areas most likely to break — think about the service layer, the webhook upsert logic, and how filters interact with pagination.
- We care more about what you chose to test and why than raw coverage numbers.
- You're free to test at whatever level you think is appropriate (unit, integration, or both).
- Be ready to discuss your testing strategy and any trade-offs you made in the follow-up interview.


---

### Task 4 — UX & Accessibility Audit

The frontend has a number of UX and accessibility issues. There is no explicit list — part of the task is identifying them yourself.

Review the app with fresh eyes, as a user and as an engineer. Consider how it behaves across different interaction modes, and how it communicates state to users.

Fix what you find. Be prepared to walk through your findings and reasoning in the follow-up technical interview.

---

## AI Usage

Usage of AI tools is fine. If you use AI, we are interested in how you collaborated with it:
the prompts or chat history, where it influenced your design, implementation, or debugging
decisions, and where you chose to accept, reject, or adapt its suggestions.

We will challenge you on the decisions you made during the follow-up conversation. If you
offload the entire exercise to AI and do not understand the approaches taken, you may struggle to answer our questions.

---

## Evaluation Criteria

| Area            | What we look at                                                                        |
|-----------------|----------------------------------------------------------------------------------------|
| Correctness     | Does pagination work end-to-end? Is the bug properly identified and fixed?             |
| Code quality    | Clean, idiomatic Java/TypeScript; no unnecessary abstractions                          |
| UX              | Smooth pagination; sensible loading and empty states; usable interface                 |
| Accessibility   | Correct semantic HTML; keyboard navigability; screen reader compatibility              |
| Communication   | Clear explanation of the bug, UX issues found, and the reasoning behind each fix       |

---

## Tech Stack

### Backend
- Java 21
- Spring Boot 3.3
- Spring Data JPA
- H2 (in-memory database)

### Frontend
- React 18
- TypeScript
- Vite
- TanStack Query v5 (React Query)
- CSS Modules

---

## Fix Pass (2026-12-14)

Implemented on branch `fix/treatwell-tasks`. Baseline before changes: backend
compiled (`BUILD SUCCESS`), and the project had **no tests at all** (no
`src/test`, no test dependency in `pom.xml`).

### Task 1 — Paginated transaction loading
- Backend: `TransactionRepository.findTransactions` now returns
  `Page<Transaction>` with a `Pageable`, keeping the same JPQL filters and the
  stable ordering (`fulfilmentDate DESC, id DESC`). `TransactionService`
  clamps the request: page size is capped at **10**, a size below 1 falls back
  to 10, and a negative page falls back to 0. `GET
  /api/suppliers/{supplierId}/transactions` accepts `page` (default 0) and
  `size` (default 10), and `TransactionListResponse` now also returns `page`,
  `size`, `totalElements`, `totalPages`, and `hasNext`. Totals are computed
  from the filtered query, not the whole table.
- Frontend: `useTransactions` now uses TanStack Query's `useInfiniteQuery`
  (page parameter threaded through `fetchTransactions`), pages are flattened
  in `BalanceOverview`, and a real **Load more** button (disabled while the
  next page is fetching) is shown only while `hasNext` is true.
- Known trade-off: closing balances in the list are computed over the pages
  loaded so far, so a date group's closing balance can change as more pages
  load. Computing true closing balances for partial pages would need a
  dedicated balance endpoint; left as-is and noted here rather than hidden.

### Task 2 — Webhook upsert bug
- Bug: `TransactionService.upsertFromWebhook` looked the existing row up with
  `repository.findBySourceId(event.sourceId())` — `sourceId` **alone**. A
  `sourceId` is only unique within its originating system / transaction type:
  an ORDER webhook with `sourceId "1"` (order system) and a PAYOUT webhook
  with `sourceId "1"` (remittance system) are two different transactions.
  The second webhook found and mutated the first row in place — overwriting
  its type, amounts, status and dates — so one transaction silently
  disappeared and no second row was ever created. The seed data masks this
  because its source ids (`1`–`32`) happen to be globally unique.
- Fix: the lookup is now `findBySourceIdAndTransactionType(sourceId,
  transactionType)`, with the type parsed before the lookup. A same-type
  repeat webhook still updates the existing row in place (true upsert,
  preserved and tested). Defence in depth: `schema.sql` gains a unique index
  on `(source_id, transaction_type)`.
- Noted, not changed: `WebhookController` returns `201 Created` even for an
  update, and the webhook service never sets `referenceType`. Both are
  pre-existing and out of scope for this fix.

### Task 3 — Tests (9 tests, all passing)
Added `spring-boot-starter-test` (test scope). Final counts, verified with
`mvn test` (JDK 21): **Tests run: 9, Failures: 0, Errors: 0, Skipped: 0**.
- `TransactionServiceTest` (4, Mockito unit tests): ORDER/PAYOUT `sourceId`
  collision creates two transactions and leaves the ORDER row untouched
  (regression for Task 2); same type + `sourceId` updates in place; page size
  50 is clamped to 10; negative page / non-positive size are normalised.
- `TransactionApiIntegrationTest` (5, `@SpringBootTest` + MockMvc against the
  32 seeded rows for supplier 1001): default page returns 10 items with
  `totalElements=32`, `totalPages=4`, `hasNext=true`; `size=50` is clamped to
  10; pages 0–3 partition the full set with no overlap or gaps (last page 2
  items, `hasNext=false`); `type=PAYOUT` reports the filter-accurate total
  (4, not 32); webhook ORDER then PAYOUT with the same `sourceId` creates two
  rows (run against a separate supplier id so test order cannot pollute the
  seeded totals), and a same-type repeat updates in place.

### Task 4 — UX / accessibility
Fixed (frontend verified with `npm run build`: `tsc` + Vite build pass):
- Page title was a `<div>`; it is now an `<h1>`, and the app root is a
  `<main>` landmark.
- Filter tabs were `<div onClick>`; they are now real `<button>`s inside a
  `role="tablist"`, with `role="tab"` and `aria-selected`, plus a visible
  active-tab style (the `active` class previously had no CSS at all).
- Transaction cards were clickable `<div>`s; they are now real `<button>`s
  with an `aria-label` describing the transaction.
- The details panel had no dialog semantics and its close control was a
  `<span onClick>`; the panel now has `role="dialog"`, `aria-modal="true"`
  and `aria-labelledby`, the close control is a `<button>` with
  `aria-label="Close transaction details"`, and focus is moved to it when
  the dialog opens (the pre-existing Escape-to-close already worked and is
  kept).
- Query errors were silently ignored; there is now an error state with
  `role="alert"` and a Retry button, an explicit empty state for a filter
  with no matches, and the loading text carries `role="status"` /
  `aria-live="polite"`.
Documented, not fixed in this pass: there is no full focus trap in the
details dialog and focus is not returned to the invoking card on close;
status/amount meaning is still partly conveyed by colour (text status labels
do exist); colour-contrast ratios were not measured, so no contrast claim is
made.
