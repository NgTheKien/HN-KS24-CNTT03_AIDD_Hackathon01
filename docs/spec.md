# Đặc tả nghiệp vụ — HomeNest Booking (Đề 10)

## 1. Quy ước nền
- **Ngày hệ thống (`TODAY`):** đọc từ `HOMENEST_TODAY` (mặc định `2026-12-18`), không dùng đồng hồ hệ thống.
- **Kỳ ở:** gồm các đêm `d` thoả `checkInDate <= d < checkOutDate`. Số đêm = `ChronoUnit.DAYS.between(checkInDate, checkOutDate)`.
- **Trùng phòng:** hai đơn cùng phòng trùng khi có chung ít nhất 1 đêm (`checkInA < checkOutB && checkInB < checkOutA`). Trả phòng ngày X và nhận phòng ngày X **không** trùng. Chỉ đơn `BOOKED` hoặc `CHECKED_IN` giữ phòng; `CANCELLED` và `CHECKED_OUT` không giữ phòng.
- **Số ngày báo trước (`noticeDays`):** `ChronoUnit.DAYS.between(TODAY, checkInDate)`.
- **Tiền tệ:** số nguyên VND, làm tròn đến đồng (0,5 làm tròn lên).
- **Định dạng lỗi:** `{ "error": "..." }` với HTTP `400`, `404`, `409`.

---

## 2. Yêu cầu chức năng & Trường hợp biên

### 2.1. Mục 4.1 — Sửa lọc theo ngày, lọc theo số đêm tối thiểu, và nhận phòng
1. **Sửa lọc theo ngày (`GET /api/bookings?date=YYYY-MM-DD`)**
   - Trả tất cả đơn có khách ở đêm `D`: `!checkInDate.isAfter(D) && checkOutDate.isAfter(D)` (tức `checkInDate <= D < checkOutDate`).
   - *Biên:* Đơn nhận phòng đúng ngày `D` (VD `#1` với `D=2026-12-18`) **có** trong kết quả; đơn trả phòng đúng ngày `D` (VD `#4` với `D=2026-12-18`) **không** có. Kết hợp được với `status` và `minNights`.
2. **Lọc theo số đêm tối thiểu (`GET /api/bookings?minNights=N`)**
   - Giữ các đơn có `nights >= minNights` (gồm cả đơn có đúng `minNights` đêm).
   - *Biên:* `minNights` phải là số nguyên `>= 1`. Giá trị `0`, số âm (`-1`), số thập phân (`2.5`), hoặc chữ (`abc`) → `400`.
   - Kết hợp đồng thời với `status` và/hoặc `date` (AND).
3. **Nhận phòng (`POST /api/bookings/{id}/check-in`)**
   - Chuyển `BOOKED` → `CHECKED_IN`, trả `{ "booking": ... }`.
   - *Biên:*
     - Không tìm thấy `id` → `404`.
     - Trạng thái khác `BOOKED` (`CHECKED_IN`, `CHECKED_OUT`, `CANCELLED`) → `409`.
     - Chỉ nhận phòng khi `checkInDate <= TODAY < checkOutDate`. Khách đến trễ (`checkInDate < TODAY < checkOutDate`, VD `#14` nhận `12-17`, trả `12-19`, `TODAY=12-18`) vẫn được nhận phòng.
     - Chưa tới ngày nhận phòng (`TODAY < checkInDate`, VD `#2`) hoặc đã tới/qua ngày trả phòng (`TODAY >= checkOutDate`) → `409`.

### 2.2. Mục 4.2 — Đổi ngày nhận phòng có tính phí và lưu lịch sử
- **Endpoint:** `POST /api/bookings/{id}/change-date` với body `{ "newCheckInDate": "YYYY-MM-DD" }`.
- **Xem lịch sử:** `GET /api/bookings/{id}` trả `{ "booking": ..., "history": [...] }` sắp xếp tăng dần theo `id`.
- **Bảng MySQL:** `date_change_logs` (`id`, `booking_id`, `old_check_in_date`, `new_check_in_date`, `notice_days`, `fee`, `changed_date`), tự tạo bởi Hibernate `ddl-auto=update`.
- **Thứ tự kiểm tra & trường hợp biên:**
  1. `newCheckInDate` thiếu, sai định dạng `YYYY-MM-DD`, hoặc ngày không có thật (VD `2026-02-30`) → `400`.
  2. Không tìm thấy `id` → `404`.
  3. Trạng thái khác `BOOKED` → `409`.
  4. `newCheckInDate < TODAY` hoặc `newCheckInDate.equals(oldCheckInDate)` → `400`.
  5. Ngày nhận phòng hiện tại đã qua (`oldCheckInDate < TODAY`, VD `#14`) → `409`.
  6. Số lần đổi hiện tại `>= 2` (VD `#9`) → `409`.
  7. Giữ nguyên số đêm: `newCheckOutDate = newCheckInDate.plusDays(nights)`.
  8. Kiểm tra trùng phòng trong các đơn khác (`other.id != booking.id`) có trạng thái `BOOKED` hoặc `CHECKED_IN`. Đơn `CANCELLED` hoặc `CHECKED_OUT` **không** chặn. Đơn khác nhận phòng đúng ngày `newCheckOutDate` hoặc trả phòng đúng `newCheckInDate` **không** chặn. Trùng → `409`.
- **Phí đổi ngày (tính theo `noticeDays = TODAY -> oldCheckInDate`):**
  - `noticeDays >= 7`: `0`.
  - `3 <= noticeDays <= 6`: `Math.round(roomCharge * 0.10)`.
  - `0 <= noticeDays <= 2`: `Math.round(roomCharge * 0.25)`.
- **Cập nhật & phản hồi:** Cập nhật `checkInDate`, `checkOutDate`, `changeCount += 1`, `changeFee += fee`, lưu 1 dòng vào `date_change_logs`, trả `{ "booking": ..., "fee": ..., "history": [...] }`.

### 2.3. Mục 4.3 — Huỷ đặt phòng, đổi phòng cùng hạng (tự quyết), và báo cáo theo ngày
1. **Huỷ đặt phòng (`POST /api/bookings/{id}/cancel`)**
   - Không tìm thấy `id` → `404`.
   - Trạng thái khác `BOOKED` → `409`.
   - Đã qua ngày nhận phòng (`checkInDate < TODAY`, VD `#14`) → `409`. Huỷ đúng ngày nhận phòng (`checkInDate == TODAY`, VD `#1`) vẫn được phép (`noticeDays = 0`).
   - Số đêm phạt:
     - `noticeDays >= 7`: `0` đêm.
     - `3 <= noticeDays <= 6`: `1` đêm.
     - `0 <= noticeDays <= 2`: `2` đêm.
     - Chặn trần: `penaltyNights = Math.min(penaltyNights, nights)` (VD đơn 1 đêm `#13` chỉ phạt tối đa 1 đêm).
   - `cancelFee = penaltyNights * nightlyRate`; `refundAmount = roomCharge - cancelFee`. Không hoàn `changeFee` đã thu.
   - Lưu `cancelFee`, `refundAmount`, `status = CANCELLED`, `cancelledDate = TODAY`. Trả `{ "booking": ... }`.
   - Sau khi `CANCELLED`, gọi đổi ngày hoặc nhận phòng đều trả `409`.

2. **Quy tắc tự quyết: Đổi sang phòng khác cùng hạng (`POST /api/bookings/{id}/change-room`)**
   - **Câu hỏi nghiệp vụ:** Khi khách muốn đổi sang phòng khác cùng hạng (VD phòng đang ở bị hỏng điều hoà), hệ thống có cho đổi không, áp dụng cho trạng thái nào, chênh lệch giá đêm giữa hai phòng xử lý ra sao, và có tính vào số lần đổi ngày không?
   - **Quyết định:**
     - **Cho phép đổi phòng cùng hạng** qua `POST /api/bookings/{id}/change-room` với body `{ "newRoomId": <long> }`.
     - **Trạng thái được phép:** `BOOKED` hoặc `CHECKED_IN`. Các trạng thái `CHECKED_OUT` và `CANCELLED` → `409`.
     - **Kiểm tra hợp lệ:**
       - `newRoomId` thiếu/null → `400`.
       - Không tìm thấy đơn hoặc không tìm thấy phòng mới → `404`.
       - `newRoomId` trùng với phòng hiện tại của đơn → `400`.
       - Phòng mới khác hạng (`newRoom.roomType != currentRoom.roomType`) → `409`.
       - Phòng mới bị trùng lịch với đơn `BOOKED`/`CHECKED_IN` khác trong kỳ `[checkInDate, checkOutDate)` → `409`.
     - **Tính tiền khi hai phòng cùng hạng khác giá đêm:** Giữ nguyên `nightlyRate` và `roomCharge` đã thanh toán của đơn (không phụ thu, không hoàn chênh lệch).
     - **Ảnh hưởng đến số lần đổi ngày:** Không tăng `changeCount` và không cộng `changeFee`.
   - **Lý do:** Đổi phòng cùng hạng trong vận hành homestay thường xuất phát từ sự cố phòng (hỏng điều hoà, rò nước) hoặc yêu cầu hỗ trợ vị trí phòng cho khách đang ở (`CHECKED_IN`) hoặc sắp đến (`BOOKED`). Giữ nguyên `nightlyRate` và `roomCharge` tránh làm phiền khách bằng chênh lệch nhỏ cùng hạng và giữ nhất quán báo cáo doanh thu đã thu trước; tách biệt với `changeCount` để không phạt nhầm khách vào hạn mức 2 lần đổi ngày.
   - **Ca kiểm tiêu biểu:**
     - Thành công: Đơn `#3` (`CHECKED_IN`, Room 201 `DELUXE`, `2026-12-16` → `2026-12-19`, `nightlyRate=800000`, `roomCharge=2400000`) đổi sang Room 203 (`id=7`, `DELUXE`, `900000/đêm`) → `200`, `room.id=7`, giữ nguyên `nightlyRate=800000`, `roomCharge=2400000`, `changeCount=0`.
     - Lỗi khác hạng: Đơn `#3` (`DELUXE`) đổi sang Room 101 (`id=1`, `STANDARD`) → `409`.
     - Lỗi trùng lịch: Đơn `#3` đổi sang Room 202 (`id=6`, đang có đơn `#4` ở `12-17..12-18`) → `409`.
     - Lỗi trạng thái: Đơn `#10` (`CHECKED_OUT`) đổi phòng → `409`.

3. **Báo cáo theo một ngày (`GET /api/reports/daily?date=YYYY-MM-DD`)**
   - Thiếu `date` hoặc sai định dạng/ngày không tồn tại → `400`.
   - `occupiedRooms`: số đơn có `status != CANCELLED` và `checkInDate <= D < checkOutDate`.
   - `totalRooms`: tổng số phòng trong bảng `rooms`.
   - `occupancyRate`: `totalRooms == 0 ? 0 : (int) Math.round(occupiedRooms * 100.0 / totalRooms)` (0,5 làm tròn lên; VD `3 / 8 = 37.5% -> 38`).
   - `roomRevenue`: tổng `nightlyRate` của các đơn có khách ở đêm `D` (`status != CANCELLED` và `checkInDate <= D < checkOutDate`).
   - `cancellationPenalty`: tổng `cancelFee` của các đơn `CANCELLED` có `cancelledDate == D`.
   - Trả JSON: `{ "date", "totalRooms", "occupiedRooms", "occupancyRate", "roomRevenue", "cancellationPenalty" }`.

---

## 3. Phạm vi không làm (Out of Scope)
- Không xây dựng đăng nhập, phân quyền, hay quản lý tài khoản nhân viên.
- Không thêm chức năng trả phòng (`CHECKED_OUT`), quản lý CRUD phòng, hay thanh toán trực tuyến.
- Không cho phép nâng/hạ hạng phòng (khác `roomType`) trong API đổi phòng.
- Không sửa `database/init.sql` và không sửa `sample-agent.diff`.
