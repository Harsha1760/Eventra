# Eventra

Eventra is a full-stack event booking and management platform built for discovering events, reserving seats, and managing reservations for both users and administrators.

It combines a React + Vite frontend with a Spring Boot backend and MySQL database to deliver a complete event ticketing experience.

## Overview

Eventra enables:

- browsing upcoming events and venues
- viewing seat categories and pricing
- booking tickets for selected seats
- managing user profiles and authentication
- handling admin operations for events, venues, seats, and bookings
- secure JWT-based API access with role-based authorization

## Tech Stack

### Frontend
- React 19
- Vite
- React Router
- Lucide React
- JavaScript

### Backend
- Java 17
- Spring Boot 4.1.1
- Spring Security
- Spring Data JPA
- MySQL
- Flyway
- JWT authentication

## Project Structure

```text
Eventra/
├── backend/              # Spring Boot API and database layer
├── frontend/             # React frontend application
├── .gitignore
├── README.md             # Project overview and setup
└── LICENSE               # (if added later)
```

## Features

- user signup and login
- JWT-based protected routes
- public event and venue browsing
- seat selection and pricing validation
- booking creation and cancellation
- admin dashboard capabilities for event and venue management
- secure handling of booking and seat history

## Run the Application

### Frontend

```bash
cd frontend
npm install
npm run dev
```

The frontend runs on the default Vite port, usually:

- http://localhost:5173

### Backend

```bash
cd backend
./mvnw clean install
./mvnw spring-boot:run
```

The backend runs on:

- http://localhost:4040

## Environment Setup

Make sure MySQL is running and configure the backend environment variables as defined in:

- `backend/.env.example`

## Documentation

The backend includes detailed project documentation:

- `backend/README.md`
- `backend/API_DOCUMENTATION.md`
- `backend/BACKEND_ARCHITECTURE.md`
- `backend/DATABASE_SCHEMA.md`
- `backend/SETUP_GUIDE.md`

## Repository Links

- Frontend: `frontend/`
- Backend: `backend/`
- Live app: https://eventra-pi-black.vercel.app

## License

This project does not currently declare a license in the repository metadata.

---

Built for event booking, seat management, and admin operations.
