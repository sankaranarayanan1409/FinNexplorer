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
- Support structured, category-specific feedback via metrics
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
- Submit one review per transaction (rating + optional metric ratings)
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
- View aggregated metrics and ratings dashboard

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
Backend updates transaction (status: completed)
        ↓
Review unlocked for that transaction
        ↓
Customer submits review (overall rating + optional metric ratings)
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
| created_at | TIMESTAMP | |

---

### Business Metrics
Defines what dimensions can be rated per business type.

Examples:
- Restaurant → food_quality, service, ambience
- Salon → cleanliness, staff_behavior

| Field | Type | Notes |
|---|---|---|
| id | UUID | Primary key |
| business_type_id | UUID | FK → business_types.id |
| metric_name | VARCHAR | e.g., "food_quality" |
| created_at | TIMESTAMP | |

---

### Transactions
Tracks the full lifecycle of a payment request, from QR generation to completion.

| Field | Type | Notes |
|---|---|---|
| id | UUID | Primary key; embedded in QR code |
| business_id | UUID | FK → businesses.id |
| user_id | UUID | FK → users.id; nullable until customer scans |
| amount | DECIMAL | Set by business at request time |
| status | ENUM | `requested` → `initiated` → `completed` / `failed` |
| gateway_order_id | VARCHAR | Razorpay order ID |
| gateway_payment_id | VARCHAR | Razorpay payment ID (set on completion) |
| expires_at | TIMESTAMP | Stale request cleanup (e.g., 15 min after creation) |
| created_at | TIMESTAMP | |

**State transitions:**
- `requested` — business has generated the QR, no customer action yet
- `initiated` — customer has scanned and started payment with Razorpay
- `completed` — webhook confirmed successful payment
- `failed` — payment failed or expired

Transitions are enforced server-side. Webhook calls are idempotent — reprocessing a completed transaction produces no state change.

---

### Reviews
| Field | Type | Notes |
|---|---|---|
| id | UUID | Primary key |
| transaction_id | UUID | Unique FK → transactions.id |
| user_id | UUID | FK → users.id (denormalised for query convenience) |
| business_id | UUID | FK → businesses.id (denormalised for query convenience) |
| rating | INT | 1–5 |
| comment | TEXT | Optional |
| created_at | TIMESTAMP | Indexed — used for recency weighting |

**Note:** `user_id` and `business_id` are denormalised from the transaction for query efficiency. They must always match the linked transaction record.

**Constraint:** One review per transaction (`UNIQUE` on `transaction_id`).

---

### Review Metric Ratings
Per-metric ratings for each review.

| Field | Type | Notes |
|---|---|---|
| id | UUID | Primary key |
| review_id | UUID | FK → reviews.id |
| metric_id | UUID | FK → business_metrics.id |
| rating | INT | 1–5 |

**Constraint:** One entry per `(review_id, metric_id)`.

---

## 6. Rating Formula

Ratings are **recency-weighted** — recent reviews carry more weight than older ones. No weighting by transaction amount (a frequent visitor who spends less should not be outweighed by a single large purchase).

A user who reviews the same business multiple times contributes one review per transaction, but their cumulative weight is capped to prevent dominance by a single power user.

```
weight(review) = e^(-λ * days_since_review)

business_rating = Σ(weight(r) * r.rating) / Σ(weight(r))
```

Where `λ` controls the decay rate (e.g., λ = 0.01 gives ~half-weight after ~70 days). This is tunable.

Ratings are recomputed on new review submission. For scale, pre-aggregate and cache periodically.

---

## 7. Core Workflows

### QR Generation
1. Business specifies amount in the app
2. Backend creates a transaction row with status `requested` and an `expires_at`
3. Transaction ID is returned to the app and rendered as a QR code
4. QR code contains only the transaction ID — nothing else

### Payment Flow
1. Customer scans QR
2. App sends transaction ID to backend; backend returns transaction details (amount, business name)
3. Backend creates a Razorpay order, updates transaction to `initiated`
4. Customer completes payment in-app via Razorpay SDK
5. Razorpay sends webhook to backend
6. Backend verifies webhook signature, updates transaction to `completed`
7. Review is now unlocked for that transaction

### Review Flow
- Allowed only if:
  - Transaction status = `completed`
  - No existing review for that transaction
- Review includes:
  - Overall rating (1–5, required)
  - Optional metric ratings based on business type
- A review can be edited after submission; `updated_at` is recorded but the original `created_at` is preserved for weighting

---

## 8. Validation Rules

- One review per transaction (enforced by unique constraint)
- Transaction must be in `completed` status before review is allowed
- Metric ratings must belong to the business's type
- Webhook signature must be verified before any state update
- Transaction IDs in QR must be validated server-side; client cannot pass amount or business_id directly

---

## 9. Security

- Webhook signature verification (Razorpay HMAC)
- Never trust client-side payment status — always derive from verified webhook
- JWT-based authentication for all protected endpoints
- Password hashing with BCrypt
- Phone number required at registration to raise the bar for fake account abuse
- Transaction amount is set by the business at request time and stored server-side — the client cannot modify it

---

## 10. Edge Cases

| Scenario | Handling |
|---|---|
| Payment fails | Transaction stays `failed`; review not unlocked |
| Transaction never completed | Expires after TTL (e.g., 15 min); cleaned up by scheduled job |
| Duplicate webhook | Idempotent handler — no state change if already `completed` |
| Refunded payment | Review is flagged, not deleted — a refund experience is still signal |
| Group payment | Whoever completes the digital payment gets the review — matches real UPI behaviour |
| Invalid metric submitted | Rejected if metric does not belong to the business's type |
| Editing a review | Allowed; `updated_at` recorded; `created_at` unchanged for weighting |

---

## 11. API

### Auth
| Method | Endpoint | Description |
|---|---|---|
| POST | `/auth/register` | Register with email + phone + password |
| POST | `/auth/login` | Login, returns JWT |
| POST | `/auth/forgot-password` | Send reset link to email (body: `{ email }`) |
| POST | `/auth/reset-password` | Reset password using token from email |

---

### Business
| Method | Endpoint | Description |
|---|---|---|
| GET | `/businesses/{id}` | Get business details |
| PATCH | `/businesses/{id}` | Update business details (owner only) |
| GET | `/businesses/{id}/reviews` | Get all reviews for a business |
| GET | `/businesses/type/{typeId}?city={city}` | All businesses of a type in a city |
| GET | `/businesses/type/{typeId}/top-rated?city={city}` | Top-rated businesses by type and city |
| GET | `/businesses/type/{typeId}/trending?city={city}` | Trending businesses by type and city |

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
| POST | `/reviews` | Submit a review (transaction must be completed) |
| PATCH | `/reviews/{id}` | Edit a review (original author only) |
| GET | `/users/me/reviews?businessId={id}` | Get current user's reviews for a business |

---

## 12. Tech Stack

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

## 13. Platform UI Considerations

The backend API is shared across all clients. The UI layout and feature surface differ by platform and actor.

### Customer — Mobile
| Screen | Purpose |
|---|---|
| QR Scanner | Primary entry point — camera view to scan business QR |
| Payment Confirmation | Shows business name and amount fetched from backend before paying |
| Payment Status | Live status after Razorpay handoff (pending / success / failed) |
| Review Prompt | Shown after payment completes; nudges user to leave a review |
| Review Form | Overall rating + optional metric ratings |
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
| Reviews | All reviews with ability to read comments and see metric breakdowns |
| Metrics | Aggregated charts for overall rating trend and per-metric scores |
| Profile | Edit business name, description, type, location |

---



| Table | Index | Reason |
|---|---|---|
| transactions | `business_id` | Fetch all transactions for a business |
| transactions | `user_id` | Fetch all transactions for a user |
| transactions | `status, expires_at` | Cleanup job for stale transactions |
| reviews | `business_id` | Aggregate ratings |
| reviews | `business_id, created_at` | Recency-weighted rating query |
| reviews | `user_id` | User's review history |

---

## 15. Scalability

- Stateless backend — horizontal scaling ready
- Async webhook processing (queue-based) to handle Razorpay retries gracefully
- Rating recomputation can be moved to a background job as review volume grows
- City-scoped business queries avoid full-table scans at scale

---

## 16. Future Enhancements

- Per-metric aggregated scores displayed publicly
- Business benchmarking against category averages
- Fraud pattern detection (e.g., bursts of low-value transactions from new accounts)
- AI-generated review summaries per business

---

## 17. Summary

| Property | Approach |
|---|---|
| Review authenticity | Tied to completed digital payment |
| QR security | Encodes only transaction ID; backend is source of truth |
| Rating fairness | Recency-weighted; no amount weighting; per-transaction not per-user |
| Abuse resistance | Phone verification + digital-only payments |
| State management | Explicit transaction lifecycle with idempotent webhook handling |