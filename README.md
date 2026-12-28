# FinNexplorer

Blog Post: https://finnexplorer.blogspot.com/?m=1

## saas-review

Reviews of subscription plans (Netflix, JioHotstar, Amazon Prime). A plan can be reviewed only after
uploading a receipt for it. See [design.md](design.md) and the [API](docs/api.yaml).

"Receipt uploaded" means a file that reads like a receipt was uploaded. It can be edited or forged,
so it does not prove that the reviewer paid. The file itself is not stored.

## Run it

Needs Java 21, Maven and Docker. Screenshots also need `tesseract` installed.

```bash
cd saas-review
docker compose up -d
export JWT_SECRET=$(openssl rand -base64 48 | tr -d '\n')
export RAZORPAY_KEY_ID=unused RAZORPAY_KEY_SECRET=unused
export RAZORPAY_WEBHOOK_SECRET=$(openssl rand -hex 32)
mvn spring-boot:run
```

Open http://localhost:8080.

| Variable | Needed for |
|---|---|
| `JWT_SECRET`, `RAZORPAY_*` | starting the app |
| `SPRING_DATASOURCE_URL`, `_USERNAME`, `_PASSWORD` | a database other than the local one |
| `ANTHROPIC_API_KEY` | summaries |
| `JOBS_AUDIENCE`, `JOBS_CALLER` | scheduler jobs. Empty refuses every call |

To make an admin: `UPDATE users SET is_admin = TRUE WHERE email = '...';`

Tests: `mvn verify`, with Postgres and Redis running.

## License

Copyright (c) 2026 Sankaranarayanan B

All rights reserved.

This source code is made available for viewing purposes only.
No permission is granted to use, copy, modify, merge, publish,
distribute, sublicense, or sell copies of the software without
prior written consent.
