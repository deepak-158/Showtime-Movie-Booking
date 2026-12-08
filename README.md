# Showtime: movie ticket booking platform

Spring Boot 4 (Java 21) + PostgreSQL + React (Vite). Three roles: **admin**, **theater owner**, **user**.

```
showtime/
├── docker-compose.yml          PostgreSQL, MailHog (test inbox), optional full stack
├── backend/                    Maven project (standard layout)
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/showtime/
│       │   ├── common/         ApiException, error handler, PageResponse, QR codes
│       │   ├── config/         typed properties, security, admin bootstrap, demo seed
│       │   ├── security/       JWT service and filter
│       │   ├── user/           sign-up, login, refresh tokens, email verification, password reset
│       │   ├── notification/   MailService, SmsService (generic, no domain knowledge)
│       │   ├── storage/        FileStorage port, local-disk adapter, poster endpoint
│       │   ├── movie/          catalogue and poster upload
│       │   ├── review/         ratings and reviews
│       │   ├── theater/        theaters, screens, seat layout
│       │   ├── show/           shows, per-show seat inventory, live seat stream (SSE)
│       │   ├── food/           snack menus
│       │   ├── coupon/         coupons and redemptions
│       │   ├── booking/        hold, snacks, coupon, pay, cancel, check-in, ticket email/SMS
│       │   ├── payment/        PaymentGateway port + mock adapter
│       │   ├── admin/          admin APIs
│       │   └── owner/          owner APIs and analytics
│       ├── main/resources/     application.yml, db/migration/V1 and V2
│       └── test/java/          unit tests
└── frontend/                   React app (pages, components, api client)
```

## Run it

```bash
docker compose up -d db mailhog            # PostgreSQL :5432, test inbox http://localhost:8025
cd backend && MAIL_ENABLED=true mvn spring-boot:run     # API on :8080 (Flyway builds the schema, demo data is seeded)
cd frontend && npm install && npm run dev  # UI on :5173
```

Without `MAIL_ENABLED=true`, emails and SMS are written to the API log instead (including verification and reset links), so nothing else is needed to try the app.

Full stack in containers: `docker compose --profile full up --build`, then open http://localhost:8081.

Demo logins (seeded on first start, turn off with `SEED_DEMO=false`):

| Role | Email | Password |
|---|---|---|
| Admin | admin@showtime.dev | Admin@123 |
| Theater owner | owner@showtime.dev | Owner@123 |
| User | user@showtime.dev | User@123 |

Demo coupons: `FIRST100` (Rs 100 off, min Rs 300) and `SAVE20` (20% off up to Rs 150, min Rs 400).

## Features

**Customers**: browse by city, date and show, live seat map, 5-minute seat hold, snack ordering, coupons, mock payment, ticket with QR code by email and SMS, cancel, rate and review movies they booked.

**Theater owners**: register theaters (admin approval), screens with generated seat layouts, shows, snack menu per theater, paginated bookings, per-show occupancy and revenue, revenue reports (daily revenue, top movies, by theater, snack sales, discounts), QR/code check-in at the entrance.

**Admins**: movies with poster upload, coupons, theater approval, users (search, enable or disable), platform totals. Every table is paginated server-side.

**Accounts**: short-lived access token (15 minutes) plus a rotating refresh token in an httpOnly cookie, email verification, password reset, sign-out on all devices after a reset.

## Design decisions

**No double booking.** Each show has one `show_seats` row per seat. Holding seats runs `SELECT ... FOR UPDATE` on those rows in id order, so overlapping requests queue instead of deadlocking. The loser gets a clear 409.

**Booking lifecycle.** `PENDING` (seats locked 5 minutes) then `CONFIRMED`, or `CANCELLED` / `EXPIRED`. A sweeper releases lapsed holds, and a lapsed hold also counts as free at lock time, so correctness never depends on the sweeper.

**Money is computed in one place.** `ticket + snacks - discount = total`. Coupons discount tickets only. Redemption is an atomic counter update (`WHERE used_count < usage_limit`) inside the payment transaction, so two people cannot take the last redemption, and a failed payment rolls the redemption back. One use per customer is a database unique constraint.

**Live seats over SSE.** Booking code publishes a `SeatsChangedEvent` inside its transaction; a listener pushes it to open seat maps only after commit. The sweeper sends a refresh signal. In-memory broadcasting suits one instance; with several, relay the event through Redis pub/sub.

**Notifications never block or fail a payment.** The ticket email (with inline QR) and SMS are sent from an after-commit, asynchronous listener. `MailService` and `SmsService` fall back to logging when unconfigured.

**Sessions.** The access token is held in memory only. The refresh token is random, stored as a SHA-256 hash, used once, and rotated. Presenting a used token revokes every session for that user (with a short grace window for two tabs racing). Disabled users are cut off at the next refresh, within 15 minutes.

**Tokens for email links** are single-use, hashed, and expire. "Forgot password" answers the same way whether or not the email exists.

**Uploads.** Behind a `FileStorage` port. The local adapter checks the file's magic bytes (not its name), caps size at 2 MB, generates its own file names, and only serves names matching that pattern.

**The database enforces the important rules.** A PostgreSQL exclusion constraint stops overlapping shows on a screen. Unique constraints cover seats, reviews and redemptions. Flyway owns the schema, Hibernate only validates it.

**Layering.** Package by feature, no package cycles (notification, storage, coupon and food know nothing about bookings), thin controllers, DTOs at the boundary, `open-in-view` off, a `Clock` bean for testable time rules.

## Configuration (environment variables)

| Variable | Purpose | Default |
|---|---|---|
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | PostgreSQL | localhost, showtime |
| `JWT_SECRET` | signs access tokens (use 32+ random characters) | dev value |
| `FRONTEND_URL` | base of links in emails | http://localhost:5173 |
| `MAIL_ENABLED`, `MAIL_HOST`, `MAIL_PORT`, `MAIL_USER`, `MAIL_PASSWORD`, `MAIL_AUTH`, `MAIL_STARTTLS`, `MAIL_FROM` | SMTP | off (logs) |
| `SMS_URL`, `SMS_API_KEY` | SMS gateway; posts `{"to","message"}` as JSON | off (logs) |
| `REQUIRE_VERIFIED_EMAIL` | block booking until the email is verified | false |
| `COOKIE_SECURE` | mark the refresh cookie Secure (set true on HTTPS) | false |
| `UPLOAD_DIR` | where posters are stored | ./uploads |
| `REVIEW_REQUIRE_WATCHED` | only allow reviews after the show started | false |
| `CORS_ORIGINS` | allowed browser origins | http://localhost:5173 |
| `SEED_DEMO` | create demo users, movies, shows | true |

## API summary

| Area | Endpoints |
|---|---|
| Auth | `POST /api/auth/register`, `login`, `refresh`, `logout`, `verify-email`, `resend-verification`, `forgot-password`, `reset-password`, `GET /api/auth/me` |
| Public | `GET /api/movies`, `/api/movies/{id}`, `/api/movies/{id}/reviews`, `/api/cities`, `/api/shows?movieId&city&date`, `/api/shows/{id}/seats`, `/api/shows/{id}/seats/stream` (SSE), `/api/shows/{id}/food`, `/api/posters/{file}` |
| User | `POST /api/bookings` (hold), `GET /api/bookings`, `GET /api/bookings/{id}`, `PUT .../food`, `POST/DELETE .../coupon`, `POST .../pay`, `POST .../cancel`, `GET .../qr`, `/api/user/reviews/{movieId}` (GET, PUT, DELETE) |
| Owner | `/api/owner/theaters`, `.../screens`, `.../food`, `/api/owner/food/{id}`, `/api/owner/shows`, `/api/owner/bookings`, `/api/owner/analytics/summary?days=`, `POST /api/owner/checkin` |
| Admin | `/api/admin/movies` (+ `POST /{id}/poster`), `/api/admin/coupons`, `/api/admin/theaters`, `/api/admin/users`, `/api/admin/stats` |

List endpoints for admin and owner accept `page` and `size` and return `{content, page, size, totalElements, totalPages}`. Paying with method `DECLINE` simulates a failed payment.

## Known limits and next steps

- Payment is a mock. A real flow should create an order, confirm by webhook, and refund on cancel.
- Owner reports aggregate in memory over one owner's bookings. For a large chain, move them to SQL `GROUP BY` or a reporting view.
- The seat stream is in-memory (single instance). Use Redis pub/sub when you scale out.
- Add rate limiting on login and forgot-password.
- Integration tests with Testcontainers, including two threads racing for one seat.

The Spring Boot version is pinned to 4.0.0 in `backend/pom.xml`; bump to the latest 4.0.x patch when you build.
