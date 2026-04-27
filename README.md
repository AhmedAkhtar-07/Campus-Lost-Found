# Campus Lost & Found + Bartering + Auctions

Team 5 — SE2004 BSE-4A, FAST-NUCES

## Stack
- **Backend:** Spring Boot 3.5, Java 17, Spring Data JPA, Spring Security, MySQL
- **Frontend:** React 18, Vite, plain CSS (Tailwind to be added in a later slice)
- **DB:** MySQL 8+

## One-time setup
1. MySQL running locally on port 3306. Default config uses user `root` with empty password. Override via env vars `DB_USER` / `DB_PASSWORD`.
2. DB `lostfound` will be auto-created on first run.

## Run
Two terminals.

**Backend:**
```
cd backend
./mvnw spring-boot:run
```
Listens on `http://localhost:8080`. Health: `http://localhost:8080/api/ping`.

**Frontend:**
```
cd frontend
npm install
npm run dev
```
Open `http://localhost:5173`. You should see a JSON payload from the ping endpoint.

## Demo admin account
A default admin is auto-seeded on first backend boot (any laptop, any fresh DB):

- **Email:** `admin@lostfound.local`
- **Password:** `admin123`

To log in as a student, register a normal account at `/register`.

Override via env vars before running the backend if you want different creds:
`APP_ADMIN_SEED_EMAIL`, `APP_ADMIN_SEED_PASSWORD`, `APP_ADMIN_SEED_NAME`.

## Folder layout
```
backend/    Spring Boot (Maven)
frontend/   Vite + React
```
