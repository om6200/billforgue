# BillForge

Multi-tenant subscription billing API with a React admin UI.

## What it does

Companies can sign up, create plans and customers, start subscriptions, record
usage, and generate invoices. A scheduled job processes subscriptions due for
renewal. The invoice screen also has an AI option to explain an invoice in plain
English.

## Tech

Java 21, Spring Boot 4, Spring Security with JWT and refresh-token rotation,
Spring Data JPA, PostgreSQL, Flyway, React, Vite, TypeScript, Tailwind, Docker,
GitHub Actions, and the Gemini API.

## Highlights

- Tenant isolation: tenant identity comes from the JWT, and foreign records
  appear as not found.
- Subscription state machine with optimistic locking through `@Version`.
- Idempotent usage ingestion using `Idempotency-Key` and a database constraint.
- Scheduled subscription renewal with invoice generation and simulated payments.
- Refresh tokens are stored hashed and checked for reuse.

## Run with Docker

From the repository root:

1. Copy `.env.example` to `.env` and replace the fake values if needed.
2. Run `docker compose up --build`.
3. Open `http://localhost:3000` for the React app.
4. The backend API is available at `http://localhost:8080`.
5. Stop the containers with `docker compose down`.

`docker compose down -v` also deletes the named PostgreSQL database volume.

## Run locally

1. Create a PostgreSQL database named `billforge`.
2. Configure `SPRING_DATASOURCE_URL`, `SPRING_DATASOURCE_USERNAME`,
   `SPRING_DATASOURCE_PASSWORD`, and `APP_JWT_SECRET` in the backend process
   environment. Set `GEMINI_API_KEY` only if you want AI invoice explanations.
3. From the repository root, start the backend with
   `.\mvnw.cmd spring-boot:run` on Windows or `./mvnw spring-boot:run` on Linux
   or macOS. The API listens on port 8080; Swagger UI is at
   `http://localhost:8080/swagger-ui.html`.
4. In another terminal, enter `frontend`, run `npm install`, then
   `npm run dev`. Open `http://localhost:5173`.

### Optional demo data

Run `.\scripts\seed.ps1` from the repository root only against an empty
`billforge` database. It creates demo records; do not run it repeatedly or on a
database containing data. Log in with `demo@demo.com` and `DemoPass123`.

## Tests

Create a separate, empty PostgreSQL database named `billforge_test`. Set
`DB_USER` and `DB_PASSWORD` for the test profile, then run from the repository
root:

```powershell
.\mvnw.cmd "-Dspring.profiles.active=test" test
```

On Linux or macOS, use `./mvnw "-Dspring.profiles.active=test" test`. The test
profile runs Flyway migrations and disables Gemini. Tests must not be pointed at
the development database.

GitHub Actions runs the backend tests against PostgreSQL and builds the
frontend on pushes to `main` and on pull requests.

## Screenshots

Screenshots to add: invoices list, invoice detail with its AI explanation, and
Swagger UI.
