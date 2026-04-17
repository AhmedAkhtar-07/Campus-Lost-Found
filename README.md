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

## Folder layout
```
backend/    Spring Boot (Maven)
frontend/   Vite + React
```
