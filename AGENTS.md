# AGENTS.md — HomeNest Booking Project Conventions

## 1. Tech Stack & Paths
- Backend: Java 17, Spring Boot 3.3.5, Spring Data JPA, MySQL 8 (`homenest-booking/backend/`), run via `./gradlew bootRun`.
- Frontend: React 18 + Vite 5 (`homenest-booking/frontend/`), build via `npm run build`.
- Database reset script: `homenest-booking/database/init.sql` (DO NOT modify).
- System date: read from `HOMENEST_TODAY` (`homenest.today`, default `2026-12-18`) via `BookingService.getToday()`. Never use `LocalDate.now()` in business logic.

## 2. Naming & Code Rules
- All new files, classes, methods, variables, API fields, tables, and columns MUST use clear English names.
- Never hardcode sample IDs, guest names, dates, or monetary amounts from `init.sql`.
- Money values are integer VND, rounded half-up to the nearest VND (`Math.round` / integer arithmetic).
- Error responses MUST use `ApiException(HttpStatus, message)` so `GlobalExceptionHandler` returns `{ "error": "..." }` with:
  - `400 Bad Request`: invalid input format, missing required parameter, invalid date, non-positive/non-integer `minNights`, `newCheckInDate < TODAY` or equal to current `checkInDate`, `newRoomId` invalid or same room.
  - `404 Not Found`: booking or room ID does not exist.
  - `409 Conflict`: invalid booking status, past check-in date, outside check-in window, max date changes exceeded, room overlap conflict, cross-tier room change.

## 3. Data & Persistence Rules
- Do NOT modify `homenest-booking/database/init.sql`.
- New tables (such as `date_change_logs`) MUST be managed as JPA `@Entity` classes so Hibernate `ddl-auto=update` creates them automatically after any `init.sql` reset.
- Keep existing endpoints (`GET /api/health`, `GET /api/rooms`, `GET /api/bookings`, `POST /api/bookings`) backward-compatible.
- Do NOT edit `sample-agent.diff`.
- NEVER commit `.env`, `backend/build/`, `backend/.gradle/`, `frontend/node_modules/`, or `frontend/dist/`.

## 4. Verification Checklist
- Backend compiles and passes unit tests: `cd homenest-booking/backend && ./gradlew test`.
- Backend starts cleanly against a freshly loaded `init.sql` and returns `200` on `GET /api/health`.
- Frontend builds with zero errors: `cd homenest-booking/frontend && npm run build`.
- Every feature (4.1, 4.2, 4.3) is verified with real HTTP requests (both success and error cases) and UI flows.
