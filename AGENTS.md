# AGENTS.md — Quy ước dự án HomeNest Booking

## 1. Công nghệ & đường dẫn
- Backend: Java 17, Spring Boot 3.3.5, Spring Data JPA, MySQL 8 (`homenest-booking/backend/`), chạy bằng `./gradlew bootRun`.
- Frontend: React 18 + Vite 5 (`homenest-booking/frontend/`), build bằng `npm run build`.
- Script khởi tạo CSDL: `homenest-booking/database/init.sql` (KHÔNG sửa tệp này).
- Ngày hệ thống: đọc từ `HOMENEST_TODAY` (`homenest.today`, mặc định `2026-12-18`) qua `BookingService.getToday()`. Không dùng `LocalDate.now()` trong logic nghiệp vụ.

## 2. Quy tắc đặt tên & lập trình
- Mọi tệp, lớp, hàm, biến, trường API, bảng và cột mới đặt bằng tiếng Anh có nghĩa.
- Không viết cứng ID, tên khách, ngày hay số tiền từ dữ liệu mẫu `init.sql`.
- Tiền tính bằng số nguyên VND, làm tròn đến đồng (0,5 làm tròn lên).
- Lỗi API bắt buộc ném `ApiException(HttpStatus, message)` để `GlobalExceptionHandler` trả về `{ "error": "..." }` với mã:
  - `400 Bad Request`: sai định dạng đầu vào, thiếu tham số bắt buộc, ngày không có thật, `minNights` không phải số nguyên `>= 1`, `newCheckInDate < TODAY` hoặc trùng `checkInDate` hiện tại, `newRoomId` thiếu hoặc trùng phòng hiện tại.
  - `404 Not Found`: không tìm thấy mã đơn hoặc mã phòng.
  - `409 Conflict`: sai trạng thái đơn, đã qua ngày nhận phòng, ngoài khoảng cho phép nhận phòng, vượt quá 2 lần đổi ngày, trùng lịch phòng, đổi sang phòng khác hạng.

## 3. Quy tắc dữ liệu & Git
- KHÔNG sửa `homenest-booking/database/init.sql` và KHÔNG sửa `sample-agent.diff`.
- Bảng mới (`date_change_logs`) khai báo bằng JPA `@Entity` để Hibernate `ddl-auto=update` tự tạo lại sau mỗi lần nạp `init.sql`.
- Giữ nguyên tương thích các API có sẵn (`GET /api/health`, `GET /api/rooms`, `GET /api/bookings`, `POST /api/bookings`).
- TUYỆT ĐỐI không commit `.env`, `backend/build/`, `backend/.gradle/`, `frontend/node_modules/`, `frontend/dist/`.

## 4. Tiêu chí kiểm chứng
- Backend biên dịch và pass unit test: `cd homenest-booking/backend && ./gradlew test`.
- Backend khởi động sạch trên `init.sql` gốc và trả `200` tại `GET /api/health`.
- Frontend build không lỗi: `cd homenest-booking/frontend && npm run build`.
- Kiểm chứng thật cả ca thành công và ca lỗi cho 4.1, 4.2, 4.3.
