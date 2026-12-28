# Subscription Review Platform

## 1. Overview

"SaaS review" here means reviews of subscriptions as a service. The first release covers consumer
subscription plans such as Netflix, Amazon Prime and JioHotstar. A person can review a plan only
after uploading a receipt that shows they paid for it.

The same backend later grows into a map of local businesses, where a review is unlocked by a
payment made through the app. That stage is outlined in section 9.

## 2. Goals

- Only people who paid for a plan can review it.
- Each plan is judged on its own. Plans of one brand are different products.
- Paying for longer, or reviewing more often, gives no extra weight.
- Store as little as possible from a receipt.

## 3. Proof of subscription

1. The user uploads a PDF, PNG or JPEG receipt of at most 5 MB (`POST /receipts`).
2. The text is read with PDFBox for a PDF, or Tesseract for a screenshot.
3. A parser per service reads the service, plan, paid period and receipt number.
4. A receipt is accepted if its paid period is current or ended in the last 5 days.
5. An accepted receipt unlocks one review of that plan for 30 days.

Unreadable or unknown receipts are refused with a reason.

The file and its text are never stored or logged, and never sent to a model. Two hashes are kept,
one of the file and one of the service and receipt number, so a receipt cannot be used twice. In
screenshot numbers, `O` and `0` are treated as the same.

A receipt can be forged or edited. Reviews are therefore labelled **"Receipt uploaded"**, never
"Verified".

## 4. Data model

| Table | What it holds |
|---|---|
| `users` | email, phone, password hash |
| `services` | a brand. Only groups plans |
| `businesses` | one row per plan. `service_id` is set, `owner_id` and `city` are empty |
| `business_types`, `business_attributes` | category of a plan and what it is rated on |
| `receipts` | user, plan, paid period, file hash, reference hash |
| `reviews` | one per receipt: rating 1-5, comment, plan version |
| `review_attribute_ratings` | optional rating per attribute |
| `user_business_rating_aggregates` | one customer's weighted sum per plan |
| `business_rating_aggregates` | weighted sum per plan |

A local business (later stage) is a row in `businesses` with no service, and its reviews are
unlocked by a row in `transactions` instead of a receipt. A review needs one of the two.

| Category | Attributes |
|---|---|
| Video streaming | content, value for money, ads, app quality, ease of cancelling |
| Shopping membership | delivery, video, app quality, value for money, ease of cancelling |

## 5. Rating formula

Ratings are recency weighted, per plan, with **one voice per customer**: a customer's reviews of a
plan are averaged into one score before they count towards the plan's rating.

```
weight(review) = e^(λ * day_of_review)
day_of_review  = days since a fixed start date, moved every year after the first 5 years

# r = one customer's reviews of the plan (current version)
customer_score(c) = Σ(weight(r) * r.rating) / Σ(weight(r))

# c = each customer who reviewed the plan
plan_rating = Σ(weight(latest review of c) * customer_score(c)) / Σ(weight(latest review of c))
```

`λ` sets the decay. 0.01 gives about half weight after 70 days.

Nothing is combined across plans, and there is no rating for a whole service.

Aggregates are updated in the same transaction as the review. The customer's aggregate row is
locked first (`SELECT FOR UPDATE`), then the plan's row, always in that order.

Reviews older than five years are archived by a yearly job, which recalculates the affected rows.

## 6. API

| Method | Endpoint | Access | Description |
|---|---|---|---|
| POST | `/auth/register` | public | email, phone, password. Returns a JWT |
| POST | `/auth/login` | public | Returns a JWT |
| GET | `/services` | public | Services with their plans |
| GET | `/plans/{id}` | public | One plan and its attributes |
| GET | `/plans/{id}/reviews` | public | Reviews of a plan |
| POST | `/receipts` | signed in | Upload a receipt |
| POST | `/reviews` | signed in | Review against an accepted receipt |
| PATCH | `/reviews/{id}` | author | Edit within 24 hours. `created_at` keeps its value |

## 7. Abuse rules

- The same file or receipt number is refused.
- A review is held for an admin when the account uploaded more than 5 receipts in a day, when a
  plan gets 5 or more first reviews in 24 hours from accounts younger than 7 days, or when the
  same comment appears across accounts.
- Register and upload are rate limited.
- Secrets come from environment variables only.

## 8. Summaries

A plan with at least 10 reviews gets a short generated summary, refreshed by a daily job. Only
review text and ratings are sent to the model.

## 9. Later: local businesses on a map

A business creates a payment request in the app and shows it as a QR code that holds only the
transaction id. The customer pays through Razorpay, and the signed webhook marks the transaction
completed and unlocks one review for 30 days. The transaction tables, webhook handler and outbox
stay in the code for this stage. Ratings, versions and one voice per customer work the same way.
An owner can reset a business's reputation after a change of ownership, at most once in two years.

The full earlier design is in this file's git history.
