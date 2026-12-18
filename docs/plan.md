# Kế hoạch triển khai — HomeNest Booking

## Bước 1: Chuẩn bị quy ước, đặc tả và kế hoạch
- Tạo `AGENTS.md`, `docs/spec.md`, `docs/plan.md`.
- **Cách kiểm:** Rà soát đủ trường hợp biên 4.1–4.3, phạm vi không làm, và quyết định đổi phòng cùng hạng. Commit tiến độ 1.

## Bước 2: Backend mục 4.1 (Sửa lọc ngày, lọc `minNights`, nhận phòng)
- Sửa `BookingController` và `BookingService`:
  - Sửa điều kiện lọc `date` thành `!checkInDate.isAfter(targetDate) && checkOutDate.isAfter(targetDate)`.
  - Thêm tham số `minNights` (validate số nguyên `>= 1`, lỗi `400`).
  - Thêm `POST /api/bookings/{id}/check-in`.
- **Cách kiểm:** Chạy `./gradlew test` (thêm unit test cho 4.1), sau đó kiểm chứng bằng `curl` trên MySQL với `init.sql` gốc (`date=2026-12-18`, `minNights=3&status=BOOKED`, `minNights=2.5`, check-in `#1`, `#14`, `#2`, `#999`).

## Bước 3: Backend mục 4.2 (Đổi ngày nhận phòng và lịch sử MySQL)
- Tạo entity `DateChangeLog`, repository `DateChangeLogRepository`, DTO `ChangeDateRequest`.
- Thêm `GET /api/bookings/{id}` và `POST /api/bookings/{id}/change-date` trong `BookingController` / `BookingService`.
- **Cách kiểm:** Chạy `./gradlew test` (unit test phí 0% / 10% / 25%, trùng phòng, đơn huỷ không chặn, giới hạn 2 lần, quá ngày, lưu lịch sử), chạy thật bằng `curl` và kiểm tra lịch sử tồn tại trong MySQL sau khi tải lại. Commit tiến độ Backend 4.1–4.2.

## Bước 4: Backend mục 4.3 (Huỷ đặt phòng, đổi phòng cùng hạng, báo cáo theo ngày)
- Tạo DTO `ChangeRoomRequest`, `DailyReportResponse`, controller `ReportController` (`GET /api/reports/daily`).
- Thêm `POST /api/bookings/{id}/cancel` và `POST /api/bookings/{id}/change-room` trong `BookingController` / `BookingService`.
- **Cách kiểm:** Chạy `./gradlew test` (unit test huỷ 0/1/2 đêm phạt, trần theo số đêm, đổi phòng cùng hạng theo đặc tả, báo cáo ngày gồm làm tròn công suất 0,5 lên) và chạy thật bằng `curl`. Commit tiến độ Backend 4.3.

## Bước 5: Frontend React (Giao diện 4.1–4.3)
- Cập nhật `frontend/src/api/bookingsApi.js`, `frontend/src/App.jsx`, `frontend/src/styles.css`:
  - Thêm ô lọc `minNights`.
  - Thêm nút **Nhận phòng**, **Đổi ngày**, **Lịch sử**, **Đổi phòng**, **Huỷ đơn** trên từng dòng đơn phù hợp.
  - Thêm panel xem lịch sử đổi ngày, form đổi ngày / đổi phòng, và thẻ **Báo cáo theo ngày**.
- **Cách kiểm:** Chạy `npm install && npm run build` không lỗi; kiểm tra thao tác thật trên giao diện và tải lại trang để chắc chắn dữ liệu/lịch sử còn nguyên, không lỗi đỏ trên Console. Commit tiến độ Frontend.

## Bước 6: Phản biện `sample-agent.diff`, hoàn thiện `submission.md` và kiểm tra Git
- Phân tích đủ 3 lỗi trong `sample-agent.diff` kèm ví dụ dữ liệu mẫu và cách sửa.
- Chạy lại toàn bộ kịch bản thực tế trên `init.sql` gốc, ghi đầu vào và kết quả thật vào `submission.md`.
- Kiểm tra `git log --oneline`, `git diff --stat <commit đầu> HEAD`, `git status` sạch, không có `.env`/build/`node_modules`. Commit cuối cùng.
