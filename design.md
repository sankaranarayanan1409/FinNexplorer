# QR-Based Verified Review System

## 1. Overview

### Problem
Online reviews are often unreliable due to fake users, manipulation, and reviews from non-customers. Anyone can leave a review on platforms like Google Maps — there is no way to verify if the person actually used the service.

### Solution
A system where only customers who complete a real digital payment via QR code can leave a review. Every review on the platform is backed by a verified transaction.

**Key Idea:** One completed payment → One unlocked review.

---

## 2. Goals & Scope

### Goals
- Enable QR-based payments for businesses
- Allow reviews only after successful payments
- Ensure one review per transaction
- Support structured, category-specific feedback via attributes
- Provide aggregated, recency-weighted business ratings

### Non-Goals
- Building a payment gateway
- Cash payment tracking (excluded by design — too easy to fake)
- Complex settlement or payout logic
- Advanced fraud detection (MVP)

---

## 3. Actors

### Customer — Mobile only
Customers interact exclusively via the mobile app. The core action — scanning a QR code — requires a camera, so a web interface is not applicable.
- Scan QR and complete payment
- Submit one review per transaction (rating + optional attribute ratings)
- Can leave multiple reviews over time, one per transaction

### Business — Mobile + Web
Businesses have two interfaces serving different contexts.

**Mobile app** (point-of-sale use):
- Generate QR codes for a specific amount at the counter
- Monitor live payment status
- Quick view of recent transactions

**Web app** (back-office use):
- Register and manage business profile
- View full payment history and transaction details
- Read and respond to reviews
- View aggregated attributes and ratings dashboard

### Notes on Dual Roles
A user can be both a customer and a business owner. Role is determined by which interface they are using — not by a fixed account type. All interfaces authenticate against the same user record and the same backend API.

---

## 4. System Architecture

### Components
- Customer Mobile App — React Native (mobile only)
- Business Mobile App — React Native (point-of-sale)
- Business Web App — TBD (back-office dashboard)
- Backend API — Spring Boot (single API serves all clients)
- Database — PostgreSQL
- Payment Gateway — Razorpay
- Webhook Handler

All three frontend clients consume the same backend API. There is no separate API for web vs mobile.

### Payment & Review Flow

```
Business initiates request
        ↓
Backend creates transaction (status: requested)
        ↓
Transaction ID embedded in QR code
        ↓
Customer scans QR → app fetches transaction details from backend
        ↓
Customer completes payment via Razorpay (status: initiated)
        ↓
Razorpay sends webhook → backend verifies signature
        ↓
Backend updates transaction (status: completed, completed_at set, review_unlock_expires_at set to +30 days)
        ↓
Review unlocked for that transaction (valid for 30 days)
        ↓
Customer submits review (overall rating + optional attribute ratings)
```

**Key principle:** The QR code contains only the transaction ID. It carries no authority — no amount, no business details. The backend is the single source of truth. This prevents QR tampering and client-side amount modification.

---

## 5. Data Model

### Users
| Field | Type | Notes |
|---|---|---|
| id | UUID | Primary key |
| email | VARCHAR | Unique |
| phone | VARCHAR | Unique, required for abuse prevention |
| password_hash | VARCHAR | BCrypt |
| created_at | TIMESTAMP | |

---

### Business Types
Defines categories (e.g., restaurant, salon)

| Field | Type | Notes |
|---|---|---|
| id | UUID | Primary key |
| name | VARCHAR | e.g., "restaurant", "salon" |

---

### Businesses
| Field | Type | Notes |
|---|---|---|
| id | UUID | Primary key |
| owner_id | UUID | FK → users.id |
| name | VARCHAR | |
| description | TEXT | |
| business_type_id | UUID | FK → business_types.id |
| city | VARCHAR | Used for city-scoped queries |
| location | VARCHAR | Full address |
| version | INT | Default 1; incremented on reputation reset |
| current_version_since | TIMESTAMP | Set on creation and on each reset; used to show "New Management" label for 90 days |
| last_reset_at | TIMESTAMP | Nullable; enforces minimum 2-year gap between resets |
| reset_count | INT | Default 0; audit trail |
| created_at | TIMESTAMP | |

---

### Business Attributes
Defines what dimensions can be rated per business type.

Examples:
- Restaurant → food_quality, service, ambience
- Salon → cleanliness, staff_behavior

| Field | Type | Notes |
|---|---|---|
| id | UUID | Primary key |
| business_type_id | UUID | FK → business_types.id |
| attribute_name | VARCHAR | e.g., "food_quality" |
| created_at | TIMESTAMP | |

---

### Transactions
Tracks the full lifecycle of a payment request, from QR generation to completion.

| Field | Type | Notes |
|---|---|---|
| id | UUID | Primary key; embedded in QR code |
| business_id | UUID | FK → businesses.id |
| business_version | INT | Snapshot of businesses.version at creation time |
| user_id | UUID | FK → users.id; nullable until customer scans |
| amount | DECIMAL | Set by business at request time |
| status | ENUM | `requested` → `initiated` → `completed` / `failed` |
| gateway_order_id | VARCHAR | Razorpay order ID |
| gateway_payment_id | VARCHAR | Razorpay payment ID (set on completion) |
| expires_at | TIMESTAMP | Stale request cleanup (15 min after creation) |
| completed_at | TIMESTAMP | Nullable; set when webhook confirms completion |
| review_unlock_expires_at | TIMESTAMP | Nullable; set to completed_at + 30 days on completion |
| created_at | TIMESTAMP | |

**State transitions:**
- `requested` — business has generated the QR, no customer action yet
- `initiated` — customer has scanned and started payment with Razorpay
- `completed` — webhook confirmed successful payment
- `failed` — payment failed or expired

Transitions are enforced server-side. Webhook calls are idempotent — reprocessing a completed transaction produces no state change.

**Razorpay idempotency:** Razorpay order creation sends the transaction `id` as the order `receipt`, with unique receipts enabled. This ensures that client retries of the QR generation request do not create duplicate Razorpay orders.

---

### Reviews
| Field | Type | Notes |
|---|---|---|
| id | UUID | Primary key |
| transaction_id | UUID | Unique FK → transactions.id |
| user_id | UUID | FK → users.id (denormalised for query convenience) |
| business_id | UUID | FK → businesses.id (denormalised for query convenience) |
| business_version | INT | Scopes review to a specific business version; matches transaction.business_version |
| rating | INT | 1–5 |
| comment | TEXT | Optional |
| created_at | TIMESTAMP | Indexed; preserved on edit; used for recency weighting |
| updated_at | TIMESTAMP | Nullable; set when review is edited |

**Note:** `user_id` and `business_id` are denormalised from the transaction for query efficiency. They must always match the linked transaction record.

**Constraint:** One review per transaction (`UNIQUE` on `transaction_id`).

---

### Review Attribute Ratings
Per-attribute ratings for each review.

| Field | Type | Notes |
|---|---|---|
| id | UUID | Primary key |
| review_id | UUID | FK → reviews.id |
| attribute_id | UUID | FK → business_attributes.id |
| rating | INT | 1–5 |

**Constraint:** One entry per `(review_id, attribute_id)`.

---

### Outbox
Tracks notification delivery to ensure at-least-once delivery via Firebase push notifications. Processed by a scheduled job.

| Field | Type | Notes |
|---|---|---|
| id | UUID | Primary key |
| transaction_id | UUID | FK → transactions.id |
| event_type | VARCHAR | e.g., `PAYMENT_COMPLETED` |
| status | ENUM | `pending` → `processing` → `sent` / `failed` |
| retry_count | INT | Default 0 |
| last_attempted_at | TIMESTAMP | Nullable |
| created_at | TIMESTAMP | |

The outbox processor runs every **30 seconds**. On each run it picks up `pending` entries, marks them `processing`, attempts Firebase delivery, and marks them `sent` or increments `retry_count` on failure. Entries that exceed a max retry threshold are marked `failed` for manual inspection.

---

## 6. Rating Formula

Ratings are **recency-weighted** — recent reviews carry more weight than older ones. No weighting by transaction amount (a frequent visitor who spends less should not be outweighed by a single large purchase).

**One voice per customer:** each transaction still gets its own review, but a customer's reviews of a business are averaged into one score before they count towards the business rating. Visiting more often adds no extra weight.

```
weight(review) = e^(λ * day_of_review)
day_of_review = Number days since a fixed start date, which is moved every year after an initial period of 5 years

# r = one customer's reviews of the business (current version)
customer_score(c) = Σ(weight(r) * r.rating) / Σ(weight(r))

# c = each customer who reviewed the business
business_rating = Σ(weight(latest review of c) * customer_score(c)) / Σ(weight(latest review of c))
```

Where `λ` controls the decay rate (e.g., λ = 0.01 gives ~half-weight after ~70 days). This is tunable.

**Aggregation updates are synchronous** — computed and persisted inside a single `@Transactional` block at review submission time. To prevent concurrent writes from racing on the same aggregation row, a `SELECT FOR UPDATE` is acquired on the row before computing the update. This serialises concurrent submissions for the same business without requiring a separate locking mechanism.

**5-year rolling window:** Reviews older than five years are archived in a yearly batch job. When a review is archived, the weighted sum and weight total for the affected user-business pair are recalculated. This is a known and accepted cost — the alternative (anchoring decay to the current moment) would require continuous recalculation of all weights as time moves forward, which is far more expensive.

---

## 7. Core Workflows

### QR Generation
1. Business specifies amount in the app
2. Backend creates a transaction row with status `requested` and an `expires_at` of 15 minutes
3. Transaction ID is returned to the app and rendered as a QR code
4. QR code contains only the transaction ID — nothing else

### Payment Flow
1. Customer scans QR
2. App sends transaction ID to backend; backend returns transaction details (amount, business name)
3. Backend creates a Razorpay order using the transaction ID as the unique receipt; updates transaction to `initiated`
4. Customer completes payment in-app via Razorpay SDK
5. Razorpay sends webhook to backend
6. Backend verifies webhook signature, updates transaction to `completed`, sets `completed_at` and `review_unlock_expires_at`
7. Review is now unlocked for that transaction for 30 days

### Review Flow
- Allowed only if:
  - Transaction status = `completed`
  - No existing review for that transaction
  - Current time is before `review_unlock_expires_at`
- Review includes:
  - Overall rating (1–5, required)
  - Optional attribute ratings based on business type
- A review can be edited after submission within 24 hours; `updated_at` is set and `created_at` is preserved for weighting

### Reputation Reset
- Owner submits request with proof of ownership transfer
- Backend checks `last_reset_at` — resets are allowed at most once every two years
- On approval: `version` is incremented, `current_version_since` is set to now, `last_reset_at` is set
- All subsequent reviews and transactions carry the new `business_version`
- Historical data is preserved but excluded from the current version's rating
- For 90 days after reset, the business profile displays a "New Management" label derived from `current_version_since`

---

## 8. Validation Rules

- One review per transaction (enforced by unique constraint)
- Transaction must be in `completed` status before review is allowed
- Review must be submitted before `review_unlock_expires_at` (30 days after completion)
- Attribute ratings must belong to the business's type
- Webhook signature must be verified before any state update
- Transaction IDs in QR must be validated server-side; client cannot pass amount or business_id directly
- Reputation reset requires `last_reset_at` to be null or more than 2 years ago

---

## 9. Security

- Webhook signature verification (Razorpay HMAC-SHA256)
- Never trust client-side payment status — always derive from verified webhook
- JWT-based authentication for all protected endpoints
- Password hashing with BCrypt
- Phone number required at registration to raise the bar for fake account abuse
- Transaction amount is set by the business at request time and stored server-side — the client cannot modify it
- Razorpay order creation uses a unique receipt to prevent duplicate orders on retry

---

## 10. Authentication

| Interface | Strategy |
|---|---|
| Customer mobile app | One-time registration (email + phone + password) → JWT |
| Business mobile app | One-time registration (email + phone + password) → JWT |
| Business web app | OTP-based login (phone OTP) → JWT |

All interfaces share the same `users` table and backend auth endpoint. The web app uses OTP because it is accessed from different devices and persistent credentials are less appropriate for a back-office dashboard.

---

## 11. Edge Cases

| Scenario | Handling |
|---|---|
| Payment fails | Transaction stays `failed`; review not unlocked |
| Transaction never completed | Expires after 15 min; cleaned up by scheduled job every 5 min |
| Duplicate webhook | Idempotent handler — no state change if already `completed` |
| Refunded payment | Review is flagged, not deleted — a refund experience is still signal |
| Group payment | Whoever completes the digital payment gets the review — matches real UPI behaviour |
| Invalid attribute submitted | Rejected if attribute does not belong to the business's type |
| Editing a review | Allowed within 24 hours of submission; `updated_at` recorded; `created_at` unchanged for weighting |
| Review window expired | Review cannot be submitted if current time is past `review_unlock_expires_at` |
| Backend crash before outbox publish | Outbox processor retries every 30 seconds; at-least-once delivery guaranteed |
| Backend down > 24 hours | Razorpay webhook retries disabled; transaction status fetched via Razorpay Fetch Payments API on recovery |

---

## 12. API

### Auth
| Method | Endpoint | Description |
|---|---|---|
| POST | `/auth/register` | Register with email + phone + password |
| POST | `/auth/login` | Login, returns JWT |
| POST | `/auth/otp/request` | Request OTP for web login (body: `{ phone }`) |
| POST | `/auth/otp/verify` | Verify OTP, returns JWT |
| POST | `/auth/forgot-password` | Send reset link to email (body: `{ email }`) |
| POST | `/auth/reset-password` | Reset password using token from email |

---

### Business
| Method | Endpoint | Description |
|---|---|---|
| GET | `/businesses/{id}` | Get business details (includes `new_management` flag if within 90 days of reset) |
| PATCH | `/businesses/{id}` | Update business details (owner only) |
| GET | `/businesses/{id}/reviews` | Get all reviews for a business (current version only) |
| GET | `/businesses/type/{typeId}?city={city}` | All businesses of a type in a city |
| GET | `/businesses/type/{typeId}/top-rated?city={city}` | Top-rated businesses by type and city |
| GET | `/businesses/type/{typeId}/trending?city={city}` | Trending businesses by type and city |
| POST | `/businesses/{id}/reset` | Request reputation reset (owner only; proof required) |

All `/businesses/type/...` endpoints are scoped to a city.

---

### Transactions
| Method | Endpoint | Description |
|---|---|---|
| POST | `/transactions` | Business creates a payment request; returns transaction ID + QR |
| GET | `/transactions/{id}` | Get transaction details (used by customer app after scan) |
| GET | `/transactions/{id}/status` | Poll transaction status |
| POST | `/transactions/webhook` | Razorpay webhook callback (signature-verified) |

---

### Reviews
| Method | Endpoint | Description |
|---|---|---|
| POST | `/reviews` | Submit a review (transaction must be completed and within 30-day window) |
| PATCH | `/reviews/{id}` | Edit a review (original author only; within 24 hours of submission) |
| GET | `/users/me/reviews?businessId={id}` | Get current user's reviews for a business |

---

## 13. Tech Stack

| Layer | Choice |
|---|---|
| Customer app (mobile) | TBD |
| Business app (mobile) | TBD |
| Business app (web) | TBD |
| Backend | Java + Spring Boot |
| Auth | Spring Security + JWT |
| ORM | Spring Data JPA |
| Database | PostgreSQL |

The web and mobile framework for the business dashboard is not yet decided. The backend API is platform-agnostic, common for both web and mobile apps.

---

## 14. Platform UI Considerations

The backend API is shared across all clients. The UI layout and feature surface differ by platform and actor.

### Customer — Mobile
| Screen | Purpose |
|---|---|
| QR Scanner | Primary entry point — camera view to scan business QR |
| Payment Confirmation | Shows business name and amount fetched from backend before paying |
| Payment Status | Live status after Razorpay handoff (pending / success / failed) |
| Review Prompt | Shown after payment completes; nudges user to leave a review |
| Review Form | Overall rating + optional attribute ratings |
| Review History | Past reviews the user has left |

### Business — Mobile
Optimised for quick, counter-side use. Minimal navigation.

| Screen | Purpose |
|---|---|
| QR Generator | Enter amount → generate QR for the customer to scan |
| Live Payment Status | Shows whether the current transaction has completed |
| Recent Transactions | Quick list of today's payments |

### Business — Web
Optimised for desktop. Broader information density, data tables, charts.

| Page | Purpose |
|---|---|
| Dashboard | Overview — recent ratings, transaction volume, review count |
| Transactions | Full paginated history with filters (date, status, amount) |
| Reviews | All reviews with ability to read comments and see attribute breakdowns |
| Attributes | Aggregated charts for overall rating trend and per-attribute scores |
| Profile | Edit business name, description, type, location |

---

## 15. Platform UI Considerations

| Table | Index | Reason |
|---|---|---|
| transactions | `business_id` | Fetch all transactions for a business |
| transactions | `user_id` | Fetch all transactions for a user |
| transactions | `status, expires_at` | Cleanup job for stale transactions |
| reviews | `business_id, business_version` | Aggregate ratings scoped to current version |
| reviews | `business_id, business_version, created_at` | Recency-weighted rating query |
| reviews | `user_id` | User's review history |
| reviews | `created_at` | 5-year archival job |
| outbox | `status, created_at` | Outbox processor polling |

---

## 16. Scheduled Jobs

| Job | Interval | Purpose |
|---|---|---|
| Transaction cleanup | Every 5 min | Expire stale `requested` transactions past `expires_at` → mark `failed` |
| Outbox processor | Every 30 sec | Deliver pending push notifications via Firebase; retry on failure |
| Rating archival | Yearly | Archive reviews older than 5 years; recalculate affected aggregates |

---

## 17. Infrastructure Notes

- **Stateless backend** — horizontal scaling ready
- **SSE / load balancer timeout** — nginx `proxy_read_timeout` must be set above the server-side idle timeout so the server always closes the SSE connection first with a proper event, not the proxy dropping it silently
- **Async webhook processing** — queue-based to handle Razorpay retries gracefully
- **City-scoped business queries** — avoid full-table scans at scale

---

## 18. Scalability

- Stateless backend — horizontal scaling ready
- SSE fan-out via Redis Pub/Sub: all SSE servers subscribe to a global channel and filter locally. Acceptable at current scale; revisit if event volume grows significantly
- Rating recomputation is synchronous at review submission, protected by `SELECT FOR UPDATE` on the aggregation row to prevent concurrent write races
- City-scoped business queries avoid full-table scans at scale

---

## 19. Future Enhancements

- Per-attribute aggregated scores displayed publicly
- Business benchmarking against category averages
- Fraud pattern detection (e.g., bursts of low-value transactions from new accounts)
- AI-generated review summaries per business

---

## 20. Summary

| Property | Approach |
|---|---|
| Review authenticity | Tied to completed digital payment |
| QR security | Encodes only transaction ID; backend is source of truth |
| Rating fairness | Recency-weighted; no amount weighting; one voice per customer, one review per transaction |
| Abuse resistance | Phone verification + digital-only payments |
| State management | Explicit transaction lifecycle with idempotent webhook handling |
| Review window | 30 days after payment completion |
| Reputation reset | Versioned; max once per 2 years; 90-day "New Management" label |
| Notification delivery | At-least-once via outbox + Firebase; 30-second retry interval |
| Concurrent writes | Serialised via `SELECT FOR UPDATE` on aggregation row |