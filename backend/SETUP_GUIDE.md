# EVENTRA — Developer Setup & Run Guide

This guide walks you through configuring, running, and testing the EVENTRA Spring Boot backend.

---

## Table of Contents
1. [System Requirements](#1-system-requirements)
2. [PostgreSQL (Neon Cloud) Database Setup](#2-postgresql-neon-cloud-database-setup)
3. [Configuration & Environment Variables](#3-configuration--environment-variables)
4. [Building & Running the Application](#4-building--running-the-application)
5. [Running Tests](#5-running-tests)
6. [CORS Configuration for React Frontend](#6-cors-configuration-for-react-frontend)
7. [Common Setup Issues & Troubleshooting](#7-common-setup-issues--troubleshooting)

---

## 1. System Requirements
- **Java**: Java Development Kit (JDK) 21 or later.
  Verify your installed version:
  ```powershell
  java -version
  ```
- **Maven**: Bundled with the project via Maven Wrapper (`mvnw` / `mvnw.cmd`). No standalone Maven installation is required.
- **PostgreSQL**: Neon Cloud PostgreSQL database `eventra` (or local PostgreSQL on port `5432`) with SSL enabled.
- **Operating System**: Windows / macOS / Linux.

---

## 2. PostgreSQL (Neon Cloud) Database Setup

1. Create a Neon project in [Neon Console](https://console.neon.tech/) and create a database named `eventra` (or use your Neon connection details).
2. Copy `backend/.env.example` to `backend/.env` and set your Neon credentials (`DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD`).
3. Flyway (`spring.flyway.enabled=true`) automatically creates all tables, indexes, and constraints from `V1__initial_schema.sql` on startup, and Hibernate validates the schema (`spring.jpa.hibernate.ddl-auto=validate`).

---

## 3. Configuration & Environment Variables

All settings are configured in [`src/main/resources/application.properties`](file:///c:/Users/G%20harsha%20vardhan/TT-2/Eventra/backend/src/main/resources/application.properties) and loaded from `.env`.

### Available Configuration Properties & Environment Variables:

| Property | Environment Variable | Default Value | Description |
|---|---|---|---|
| `spring.datasource.url` | `DB_HOST`, `DB_PORT`, `DB_NAME` (or `DB_URL`) | `jdbc:postgresql://localhost:5432/eventra?sslmode=require` | PostgreSQL JDBC connection string with SSL |
| `spring.datasource.username` | `DB_USERNAME` | — | Neon PostgreSQL username (e.g. `neondb_owner`) |
| `spring.datasource.password` | `DB_PASSWORD` | — | Neon PostgreSQL password |
| `server.port` | `PORT` | `4040` | Port the backend runs on |
| `jwt.secret` | `JWT_SECRET` | *(256-bit dev key)* | Secret key for signing JWTs |
| `jwt.expiration` | `JWT_EXPIRATION` | `86400000` | Token validity in ms (24 hours) |
| `cors.allowed-origins` | `CORS_ALLOWED_ORIGINS` | `http://localhost:5173,http://localhost:3000,http://127.0.0.1:5173` | Allowed React origins |

### Setting Environment Variables in Windows PowerShell:
```powershell
$env:DB_HOST = "your-neon-host.region.aws.neon.tech"
$env:DB_PORT = "5432"
$env:DB_NAME = "eventra"
$env:DB_USERNAME = "neondb_owner"
$env:DB_PASSWORD = "your_neon_password"
$env:JWT_SECRET = "yourVerySecret256BitKeyForProductionUse123456!"
```

---

## 4. Building & Running the Application

Navigate to the backend directory (`c:\Users\G harsha vardhan\TT-2\Eventra\backend`):

### 1. Compile the Project
```powershell
.\mvnw.cmd clean compile
```

### 2. Start the Backend Server
```powershell
.\mvnw.cmd spring-boot:run
```

Once started, the console will print:
```
Tomcat started on port 4040 (http) with context path '/'
Started BackendApplication in X.XXX seconds
```
The application is accessible at `http://localhost:4040`.

---

## 5. Running Tests

### Automated Unit & Integration Tests
```powershell
.\mvnw.cmd test
```
Runs `BackendApplicationTests`, `BookingLifecycleAndConcurrencyTests`, and `ChatServiceTest` using the isolated `test` profile (`src/test/resources/application-test.properties`), which defaults to a disposable H2 database in PostgreSQL mode so your Neon database is never modified. To target an isolated Neon branch instead, set `TEST_DB_URL`, `TEST_DB_USERNAME`, `TEST_DB_PASSWORD`, and `TEST_DB_DRIVER=org.postgresql.Driver`.

### Live End-to-End API Verification Script
A test script is available at `scratch/verify_api.ps1` that exercises all 16 core API workflows:
```powershell
powershell -ExecutionPolicy Bypass -File "C:\Users\G harsha vardhan\.gemini\antigravity\brain\f72d2284-56e5-4bde-bf37-0679f67c34f0\scratch\verify_api.ps1"
```

---

## 6. CORS Configuration for React Frontend

The backend allows requests from standard React development ports:
- `http://localhost:5173` (Vite)
- `http://localhost:3000` (Create React App)
- `http://127.0.0.1:5173`

If your React frontend runs on a different port (e.g. `http://localhost:8080`), you can override the property in PowerShell:
```powershell
$env:CORS_ALLOWED_ORIGINS = "http://localhost:5173,http://localhost:8080"
```
Or in `application.properties`:
```properties
cors.allowed-origins=http://localhost:5173,http://localhost:8080
```

---

## 7. Common Setup Issues & Troubleshooting

### 1. `password authentication failed for user "neondb_owner"`
- **Cause**: The password or username supplied in `.env` (`DB_USERNAME` / `DB_PASSWORD`) does not match your Neon PostgreSQL credentials.
- **Solution**: Verify your Neon credentials in `.env` or set them in PowerShell before running:
  ```powershell
  $env:DB_PASSWORD = "correct_password"
  .\mvnw.cmd spring-boot:run
  ```

### 2. `Web server failed to start. Port 4040 was already in use.`
- **Cause**: An earlier instance of the application is already running in the background.
- **Solution**: Find and stop the process listening on port 4040:
  ```powershell
  Get-NetTCPConnection -LocalPort 4040
  Stop-Process -Id <PID> -Force
  ```

### 3. `FATAL: database "eventra" does not exist`
- **Cause**: The PostgreSQL database `eventra` has not been created in your Neon project.
- **Solution**: Create the `eventra` database in the Neon Console (or via `psql`) and re-run the application so Flyway initializes the schema.

### 4. `403 Forbidden` on POST/PUT Endpoints
- **Cause**: The request either lacks the `Authorization: Bearer <token>` header or the authenticated user does not have the `ADMIN` role.
- **Solution**:
  - For user operations, ensure the token is present in the header.
  - For administrative operations (creating events/venues/seats), log in with an account having `role = 'ADMIN'`.

