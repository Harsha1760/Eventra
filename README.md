# Eventra — Concert & Event Ticket Booking Platform

Eventra is a full-stack concert and event ticket booking platform built with **Spring Boot 4.1.1** (Java 17/21), **React 19 + Vite**, **Neon Cloud PostgreSQL**, **Spring Security + JWT**, and **Flyway**.

---

## Architecture

- **Frontend (`frontend/`)**: React 19 + Vite SPA with editorial discovery pages, Theatre Mode seat selection, user booking management, admin dashboard, and an optional AI assistant widget. Deployed on **Vercel** (`vercel.json` SPA rewrites).
- **Backend (`backend/`)**: Layered Spring Boot REST API (`Controller → Service → Repository → PostgreSQL`) with stateless JWT authentication, role-based access control (`USER` / `ADMIN`), pessimistic seat locking (`SELECT ... FOR UPDATE`), and Flyway schema migrations. Containerized with `backend/Dockerfile` for **Render**.
- **Database**: **Neon Cloud PostgreSQL** (`eventra` database) with SSL (`sslmode=require`) and HikariCP connection pooling tuned for Neon free-tier limits.

For detailed backend internals, see:
- [backend/README.md](backend/README.md)
- [backend/BACKEND_ARCHITECTURE.md](backend/BACKEND_ARCHITECTURE.md)
- [backend/DATABASE_SCHEMA.md](backend/DATABASE_SCHEMA.md)
- [backend/API_DOCUMENTATION.md](backend/API_DOCUMENTATION.md)
- [backend/SETUP_GUIDE.md](backend/SETUP_GUIDE.md)

---

## Local Development Setup

### 1. Backend (`backend/`)
1. Copy `backend/.env.example` to `backend/.env` and fill in your Neon PostgreSQL credentials and secrets:
   - `DB_HOST` (e.g. `your-project-pooler.region.aws.neon.tech`)
   - `DB_PORT=5432`
   - `DB_NAME=eventra`
   - `DB_USERNAME=neondb_owner`
   - `DB_PASSWORD`
   - `FLYWAY_BASELINE_ON_MIGRATE=false` (for a fresh database)
   - `JWT_SECRET` (minimum 32 characters)
   - `CORS_ALLOWED_ORIGINS=http://localhost:5173,http://localhost:3000,http://127.0.0.1:5173`
   - `GROQ_API_KEY` (optional, for AI chat assistant)
2. Start the backend on port `4040`:
   ```powershell
   cd backend
   .\mvnw.cmd spring-boot:run
   ```

### 2. Frontend (`frontend/`)
1. Copy `frontend/.env.example` to `frontend/.env` (`VITE_API_BASE_URL=http://localhost:4040`).
2. Install dependencies and start Vite:
   ```powershell
   cd frontend
   npm install
   npm run dev
   ```

---

## Database Migrations & Admin Configuration

- **Flyway**: `V1__initial_schema.sql` creates all tables (`users`, `venues`, `events`, `seats`, `bookings`, `booking_seats`), foreign keys, indexes, and unique constraints (`uk_users_email`, `uk_seats_venue_seat_number`). Hibernate runs with `spring.jpa.hibernate.ddl-auto=validate`.
- **Admin Access**: Public registration (`POST /api/users`) always assigns `role = 'USER'`. Admin accounts (such as `admin123@eventra.com`) are provisioned directly in the database with `role = 'ADMIN'`.

---

## Testing

All backend tests use the isolated `test` profile (`src/test/resources/application-test.properties`), which defaults to a disposable in-memory H2 database in PostgreSQL compatibility mode so tests never mutate your Neon database.

```powershell
cd backend
.\mvnw.cmd clean test
.\mvnw.cmd clean package
```

To run the test suite against an **isolated Neon branch** or local PostgreSQL instance instead of H2:
```powershell
$env:TEST_DB_URL = "jdbc:postgresql://<neon-branch-host>:5432/eventra?sslmode=require"
$env:TEST_DB_USERNAME = "neondb_owner"
$env:TEST_DB_PASSWORD = "<branch-password>"
$env:TEST_DB_DRIVER = "org.postgresql.Driver"
.\mvnw.cmd clean test
```

Frontend checks:
```powershell
cd frontend
npm run lint
npm run build
```

---

## Deployment (Render & Vercel)

### Render (Backend Docker)
- **Root Directory**: `backend`
- **Environment**: Docker (`backend/Dockerfile`)
- **Required Env Vars**: `PORT=4040`, `DB_HOST`, `DB_PORT=5432`, `DB_NAME=eventra`, `DB_USERNAME=neondb_owner`, `DB_PASSWORD`, `FLYWAY_BASELINE_ON_MIGRATE=false`, `JWT_SECRET`, `CORS_ALLOWED_ORIGINS=https://<your-vercel-domain>` (plus `GROQ_API_KEY` if using AI chat).

### Optional backend liveness check

After deploying, open `https://<your-render-service>.onrender.com/api/health`.
An anonymous GET returns HTTP 200 with plain text `OK` and `Cache-Control: no-store`.
This only checks that Spring Boot can respond. It does not test PostgreSQL or the booking flow.

For an external check with [cron-job.org](https://console.cron-job.org/), use that URL with GET every 10 minutes
(`*/10 * * * *`), a 30-second timeout, and no credentials, headers or request body. Warm up the service
before testing the job. Review two scheduled executions in the job history. Disable the job to let
the web service idle again. Continuous checks consume [Render Free instance hours](https://render.com/docs/free).

The pool defaults to `HIKARI_MIN_IDLE=0` and `HIKARI_KEEPALIVE_MS=0` and retires idle connections
after about two minutes. This lets Neon suspend independently. The first database request after a quiet
period may take longer. Check for environment overrides if Neon stays active.

### Vercel (Frontend SPA)
- **Root Directory**: `frontend`
- **Build Command**: `npm run build` | **Output Directory**: `dist`
- **SPA Routing**: Handled by `frontend/vercel.json`.
- **Required Env Vars**: `VITE_API_BASE_URL=https://<your-render-service>.onrender.com`

---

## Known Limitations
- Seat availability on the frontend seat-selection page checks each seat via `/api/bookings/seat-check`; large venues may benefit from a single batch endpoint in a future iteration.
- Neon free-tier compute auto-suspends after inactivity; the first request after idle may take a few seconds to wake the database.
