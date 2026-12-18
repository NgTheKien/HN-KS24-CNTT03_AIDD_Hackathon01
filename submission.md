# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 10
- **Họ và tên:** *(điền họ tên của bạn trước khi push)*
- **Lớp:** *(điền tên lớp của bạn trước khi push)*
- **Link repository GitHub:** *(điền link repo `[Tên Lớp]_AIDD_Hackathon01` của bạn)*
- **Hệ điều hành:** macOS
- **Phiên bản Java, Node.js:** Java 17.0.12 (Oracle JDK 17), Node.js v26.4.0

---

## 1. Tài liệu chuẩn bị trước khi giao việc cho agent (mục 4.5)

Ghi đường dẫn các tệp quy ước dự án, đặc tả và kế hoạch trong repository (giảng viên chấm trực tiếp trên các tệp này). Ghi rõ tệp và mục chứa quyết định của bạn về trường hợp khách đổi sang phòng khác cùng hạng (mục 4.3):

```text
- Quy ước dự án cho agent: AGENTS.md
- Đặc tả nghiệp vụ (gồm trường hợp biên, phạm vi không làm): docs/spec.md
- Kế hoạch triển khai theo từng bước và cách kiểm: docs/plan.md
- Quyết định quy tắc tự quyết "Đổi sang phòng khác cùng hạng" (mục 4.3):
  Tệp docs/spec.md, mục "2.3. Mục 4.3 -> 2. Quy tắc tự quyết: Đổi sang phòng khác cùng hạng (POST /api/bookings/{id}/change-room)"
  Tóm tắt: Cho phép đổi phòng cùng hạng (RoomType giống nhau) cho đơn BOOKED hoặc CHECKED_IN nếu phòng mới trống lịch; giữ nguyên nightlyRate/roomCharge đã thanh toán và không tính vào changeCount/changeFee.
```

---

## 2. Bằng chứng chạy thật – mục 4.1 (Lọc theo ngày, theo số đêm, nhận phòng)

Ghi đầu vào và kết quả chạy thật: ca thành công và ca lỗi (VD: lọc ngày `2026-12-18`, lọc số đêm tối thiểu, số đêm sai, nhận phòng đơn chưa tới ngày, nhận phòng đơn không tồn tại).

```shell
# Chạy trên dữ liệu gốc database/init.sql với HOMENEST_TODAY=2026-12-18
curl -i "http://localhost:8080/api/bookings?date=2026-12-18"
curl -i "http://localhost:8080/api/bookings?date=2026-12-18&status=BOOKED"
curl -i "http://localhost:8080/api/bookings?minNights=3&status=BOOKED"
curl -i "http://localhost:8080/api/bookings?minNights=2.5"
curl -i "http://localhost:8080/api/bookings?minNights=0"
curl -i -X POST "http://localhost:8080/api/bookings/14/check-in"
curl -i -X POST "http://localhost:8080/api/bookings/2/check-in"
curl -i -X POST "http://localhost:8080/api/bookings/3/check-in"
curl -i -X POST "http://localhost:8080/api/bookings/999/check-in"
```

```text
[200] GET /api/bookings?date=2026-12-18
-> count=3, ids=[1, 3, 14]   (có đơn #1 nhận phòng 12-18; không có đơn #4 trả phòng 12-18)

[200] GET /api/bookings?date=2026-12-18&status=BOOKED
-> count=2, ids=[1, 14]

[200] GET /api/bookings?minNights=3&status=BOOKED
-> count=3, ids=[6, 12, 20]

[400] GET /api/bookings?minNights=2.5
-> {"error": "minNights must be a whole number >= 1"}

[400] GET /api/bookings?minNights=0
-> {"error": "minNights must be a whole number >= 1"}

[200] POST /api/bookings/14/check-in  (khách đến trễ: 12-17..12-19, TODAY=12-18)
-> {"booking": {"id": 14, "room": {"id": 8, "name": "Room 204", "roomType": "DELUXE", "nightlyRate": 1000000}, "guestName": "Cao Minh Tri", "checkInDate": "2026-12-17", "checkOutDate": "2026-12-19", "nightlyRate": 1000000, "roomCharge": 2000000, "status": "CHECKED_IN", "changeCount": 0, "changeFee": 0, "cancelFee": 0, "refundAmount": 0, "cancelledDate": null}}

[409] POST /api/bookings/2/check-in   (chưa tới ngày nhận phòng 2026-12-19)
-> {"error": "Check-in is only allowed from checkInDate to the day before checkOutDate"}

[409] POST /api/bookings/3/check-in   (đã CHECKED_IN)
-> {"error": "Only BOOKED bookings can be checked in"}

[404] POST /api/bookings/999/check-in (không tồn tại)
-> {"error": "Booking not found"}
```

---

## 3. Bằng chứng chạy thật – mục 4.2 (Đổi ngày nhận phòng và lịch sử)

Ghi các ca: báo trước từ 7 ngày, báo trước 3–6 ngày, báo trước 0–2 ngày, trùng đơn khác của cùng phòng, đổi lần 3, ngày mới sai, đã qua ngày nhận phòng, xem lịch sử.

```shell
# Đã qua ngày nhận phòng (chạy trước khi nhận phòng đơn #14)
curl -i -X POST http://localhost:8080/api/bookings/14/change-date -H "Content-Type: application/json" -d '{"newCheckInDate":"2026-12-25"}'
# Báo trước >= 7 ngày (đơn #5, nhận 12-27, báo trước 9 ngày -> phí 0)
curl -i -X POST http://localhost:8080/api/bookings/5/change-date -H "Content-Type: application/json" -d '{"newCheckInDate":"2026-12-29"}'
# Báo trước 3-6 ngày (đơn #6, nhận 12-22, báo trước 4 ngày -> phí 10% = 165.000)
curl -i -X POST http://localhost:8080/api/bookings/6/change-date -H "Content-Type: application/json" -d '{"newCheckInDate":"2026-12-28"}'
# Báo trước 0-2 ngày + đơn CANCELLED #11 không chặn (đơn #1, nhận 12-18 -> 12-22, phí 25% = 200.000)
curl -i -X POST http://localhost:8080/api/bookings/1/change-date -H "Content-Type: application/json" -d '{"newCheckInDate":"2026-12-22"}'
# Trùng đơn #8 (Room 7, 12-24..12-26) -> 409; liền kề 12-22..12-24 -> 200
curl -i -X POST http://localhost:8080/api/bookings/7/change-date -H "Content-Type: application/json" -d '{"newCheckInDate":"2026-12-23"}'
curl -i -X POST http://localhost:8080/api/bookings/7/change-date -H "Content-Type: application/json" -d '{"newCheckInDate":"2026-12-22"}'
# Đổi lần 3 (đơn #9 đã đổi 2 lần)
curl -i -X POST http://localhost:8080/api/bookings/9/change-date -H "Content-Type: application/json" -d '{"newCheckInDate":"2026-12-26"}'
# Ngày mới sai (trước TODAY, trùng ngày cũ, ngày không tồn tại)
curl -i -X POST http://localhost:8080/api/bookings/2/change-date -H "Content-Type: application/json" -d '{"newCheckInDate":"2026-12-17"}'
curl -i -X POST http://localhost:8080/api/bookings/2/change-date -H "Content-Type: application/json" -d '{"newCheckInDate":"2026-12-19"}'
curl -i -X POST http://localhost:8080/api/bookings/2/change-date -H "Content-Type: application/json" -d '{"newCheckInDate":"2026-02-30"}'
# Xem lịch sử qua API và kiểm tra trực tiếp bảng MySQL date_change_logs
curl -i "http://localhost:8080/api/bookings/1"
mysql -u root -p -e "USE homenest_db; SELECT * FROM date_change_logs;"
```

```text
[409] POST /api/bookings/14/change-date (đã qua ngày nhận phòng)
-> {"error": "The check-in date has already passed"}

[200] POST /api/bookings/5/change-date (báo trước 9 ngày, phí 0)
-> {"fee": 0, "history": [{"id": 1, "bookingId": 5, "oldCheckInDate": "2026-12-27", "newCheckInDate": "2026-12-29", "noticeDays": 9, "fee": 0, "changedDate": "2026-12-18"}], "booking": {"id": 5, "checkInDate": "2026-12-29", "checkOutDate": "2026-12-31", "roomCharge": 1000000, "changeCount": 1, "changeFee": 0, "status": "BOOKED"}}

[200] POST /api/bookings/6/change-date (báo trước 4 ngày, phí 10% = 165.000)
-> {"fee": 165000, "history": [{"id": 2, "bookingId": 6, "oldCheckInDate": "2026-12-22", "newCheckInDate": "2026-12-28", "noticeDays": 4, "fee": 165000, "changedDate": "2026-12-18"}], "booking": {"id": 6, "checkInDate": "2026-12-28", "checkOutDate": "2026-12-31", "roomCharge": 1650000, "changeCount": 1, "changeFee": 165000, "status": "BOOKED"}}

[200] POST /api/bookings/1/change-date (báo trước 0 ngày, phí 25% = 200.000; đơn #11 CANCELLED không chặn)
-> {"fee": 200000, "history": [{"id": 3, "bookingId": 1, "oldCheckInDate": "2026-12-18", "newCheckInDate": "2026-12-22", "noticeDays": 0, "fee": 200000, "changedDate": "2026-12-18"}], "booking": {"id": 1, "checkInDate": "2026-12-22", "checkOutDate": "2026-12-24", "roomCharge": 800000, "changeCount": 1, "changeFee": 200000, "status": "BOOKED"}}

[409] POST /api/bookings/7/change-date (12-23..12-25 trùng đơn #8)
-> {"error": "Room is already booked for the new nights"}

[200] POST /api/bookings/7/change-date (12-22..12-24 liền kề đơn #8, không trùng)
-> {"fee": 450000, "booking": {"id": 7, "checkInDate": "2026-12-22", "checkOutDate": "2026-12-24", "changeCount": 1, "changeFee": 450000}}

[409] POST /api/bookings/9/change-date (đã đổi 2 lần)
-> {"error": "Maximum date change limit (2) reached"}

[400] POST /api/bookings/2/change-date (2026-12-17 < TODAY)
-> {"error": "newCheckInDate cannot be in the past"}
[400] POST /api/bookings/2/change-date (2026-12-19 trùng ngày cũ)
-> {"error": "newCheckInDate must differ from the current checkInDate"}
[400] POST /api/bookings/2/change-date (2026-02-30 không có thật)
-> {"error": "newCheckInDate is not a valid calendar date"}

[200] GET /api/bookings/1
-> {"booking": {"id": 1, ..., "changeCount": 1, "changeFee": 200000}, "history": [{"id": 3, "bookingId": 1, "oldCheckInDate": "2026-12-18", "newCheckInDate": "2026-12-22", "noticeDays": 0, "fee": 200000, "changedDate": "2026-12-18"}]}

MySQL SELECT * FROM date_change_logs:
id  booking_id  changed_date  fee     new_check_in_date  notice_days  old_check_in_date
1   5           2026-12-18    0       2026-12-29         9            2026-12-27
2   6           2026-12-18    165000  2026-12-28         4            2026-12-22
3   1           2026-12-18    200000  2026-12-22         0            2026-12-18
4   7           2026-12-18    450000  2026-12-22         2            2026-12-20
```

---

## 4. Bằng chứng chạy thật – mục 4.3 (Huỷ đặt phòng và báo cáo)

Ghi các ca: huỷ báo trước từ 7 ngày, huỷ báo trước 3–6 ngày, huỷ báo trước 0–2 ngày, đơn 1 đêm bị phạt tối đa 1 đêm, huỷ đơn không ở trạng thái `BOOKED`, gọi API đổi phòng cùng hạng (theo quyết định của bạn), báo cáo một ngày, báo cáo sai tham số.

```shell
# Báo cáo trên init.sql gốc (trước khi huỷ) và ca lỗi thiếu/sai ngày
curl -i "http://localhost:8080/api/reports/daily?date=2026-12-18"
curl -i "http://localhost:8080/api/reports/daily?date=2026-12-16"
curl -i "http://localhost:8080/api/reports/daily"
curl -i "http://localhost:8080/api/reports/daily?date=2026-02-30"

# Huỷ đặt phòng: >=7 ngày (#20), 3-6 ngày (#9), 0-2 ngày (#12), đơn 1 đêm (#13), đã qua ngày (#14), sai trạng thái (#3)
curl -i -X POST "http://localhost:8080/api/bookings/20/cancel"
curl -i -X POST "http://localhost:8080/api/bookings/9/cancel"
curl -i -X POST "http://localhost:8080/api/bookings/12/cancel"
curl -i -X POST "http://localhost:8080/api/bookings/13/cancel"
curl -i -X POST "http://localhost:8080/api/bookings/14/cancel"
curl -i -X POST "http://localhost:8080/api/bookings/3/cancel"
# Sau CANCELLED không được nhận phòng hoặc đổi ngày
curl -i -X POST "http://localhost:8080/api/bookings/12/check-in"
curl -i -X POST "http://localhost:8080/api/bookings/12/change-date" -H "Content-Type: application/json" -d '{"newCheckInDate":"2026-12-28"}'

# API đổi phòng cùng hạng (quy tắc tự quyết)
curl -i -X POST http://localhost:8080/api/bookings/3/change-room -H "Content-Type: application/json" -d '{"newRoomId":7}'
curl -i -X POST http://localhost:8080/api/bookings/3/change-room -H "Content-Type: application/json" -d '{"newRoomId":1}'
curl -i -X POST http://localhost:8080/api/bookings/3/change-room -H "Content-Type: application/json" -d '{"newRoomId":6}'
curl -i -X POST http://localhost:8080/api/bookings/10/change-room -H "Content-Type: application/json" -d '{"newRoomId":7}'

# Báo cáo ngày 2026-12-18 sau khi huỷ #20, #9, #12, #13
curl -i "http://localhost:8080/api/reports/daily?date=2026-12-18"
```

```text
[200] GET /api/reports/daily?date=2026-12-18 (dữ liệu gốc)
-> {"date": "2026-12-18", "totalRooms": 8, "occupiedRooms": 3, "occupancyRate": 38, "roomRevenue": 2200000, "cancellationPenalty": 0}

[200] GET /api/reports/daily?date=2026-12-16 (dữ liệu gốc)
-> {"date": "2026-12-16", "totalRooms": 8, "occupiedRooms": 3, "occupancyRate": 38, "roomRevenue": 2200000, "cancellationPenalty": 400000}

[400] GET /api/reports/daily
-> {"error": "date must be a valid YYYY-MM-DD date"}
[400] GET /api/reports/daily?date=2026-02-30
-> {"error": "date is not a valid calendar date"}

[200] POST /api/bookings/20/cancel (báo trước 9 ngày -> phạt 0, hoàn 2.400.000)
-> {"booking": {"id": 20, "status": "CANCELLED", "cancelFee": 0, "refundAmount": 2400000, "cancelledDate": "2026-12-18"}}

[200] POST /api/bookings/9/cancel (báo trước 5 ngày -> phạt 1 đêm 450.000, hoàn 450.000, giữ changeFee=90.000)
-> {"booking": {"id": 9, "status": "CANCELLED", "changeFee": 90000, "cancelFee": 450000, "refundAmount": 450000, "cancelledDate": "2026-12-18"}}

[200] POST /api/bookings/12/cancel (báo trước 2 ngày -> phạt 2 đêm 1.000.000, hoàn 500.000)
-> {"booking": {"id": 12, "status": "CANCELLED", "cancelFee": 1000000, "refundAmount": 500000, "cancelledDate": "2026-12-18"}}

[200] POST /api/bookings/13/cancel (1 đêm, báo trước 1 ngày -> phạt tối đa 1 đêm 850.000, hoàn 0)
-> {"booking": {"id": 13, "status": "CANCELLED", "cancelFee": 850000, "refundAmount": 0, "cancelledDate": "2026-12-18"}}

[409] POST /api/bookings/14/cancel (đã qua ngày nhận phòng 12-17)
-> {"error": "Cannot cancel a booking after its check-in date"}
[409] POST /api/bookings/3/cancel (đang CHECKED_IN)
-> {"error": "Only BOOKED bookings can be cancelled"}
[409] POST /api/bookings/12/check-in (đã CANCELLED)
-> {"error": "Only BOOKED bookings can be checked in"}
[409] POST /api/bookings/12/change-date (đã CANCELLED)
-> {"error": "Only BOOKED bookings can change dates"}

[200] POST /api/bookings/3/change-room (DELUXE Room 201 -> DELUXE Room 203, giữ nightlyRate=800000, roomCharge=2400000, changeCount=0)
-> {"booking": {"id": 3, "room": {"id": 7, "name": "Room 203", "roomType": "DELUXE", "nightlyRate": 900000}, "nightlyRate": 800000, "roomCharge": 2400000, "status": "CHECKED_IN", "changeCount": 0}}
[409] POST /api/bookings/3/change-room (DELUXE -> STANDARD Room 101)
-> {"error": "Can only change to a room of the same room type"}
[409] POST /api/bookings/3/change-room (DELUXE -> Room 202 trùng đơn #4)
-> {"error": "Target room is already booked for these nights"}
[409] POST /api/bookings/10/change-room (CHECKED_OUT)
-> {"error": "Only BOOKED or CHECKED_IN bookings can change rooms"}

[200] GET /api/reports/daily?date=2026-12-18 (sau các thao tác huỷ trong ngày: 0 + 450.000 + 1.000.000 + 850.000 = 2.300.000)
-> {"date": "2026-12-18", "totalRooms": 8, "occupiedRooms": 2, "occupancyRate": 25, "roomRevenue": 1800000, "cancellationPenalty": 2300000}
```

---

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

| STT | Đoạn mã lỗi | Hậu quả khi chạy thật (ví dụ bằng dữ liệu mẫu) | Cách sửa đúng |
|---|---|---|---|
| 1 | `BookingService.java` (dòng 320–322 của diff): `bookingRepository.findByRoomId(booking.getRoom().getId()).stream().filter(other -> !other.getId().equals(booking.getId())).anyMatch(...)` | Kiểm tra trùng phòng trên **tất cả** đơn của phòng đó, bao gồm cả đơn `CANCELLED` và `CHECKED_OUT` (vi phạm quy tắc chỉ đơn `BOOKED`/`CHECKED_IN` mới giữ phòng). **Ví dụ:** Đơn `#1` (Room 101, `BOOKED`, `2026-12-18` → `2026-12-20`) đổi sang `2026-12-22` → `2026-12-24` bị chặn nhầm lỗi `409` vì trùng với đơn `#11` (Room 101, `2026-12-22` → `2026-12-24`, đã `CANCELLED`). | Dùng hàm `hasConflict(booking.getRoom().getId(), booking.getId(), newCheckInDate, newCheckOutDate)` (chỉ truy vấn `findByRoomIdAndStatusIn(roomId, ACTIVE_STATUSES)` gồm `BOOKED` và `CHECKED_IN`), và bỏ phương thức thừa `findByRoomId`. |
| 2 | `BookingService.java` (dòng 327 của diff): `long noticeDays = ChronoUnit.DAYS.between(oldCheckInDate, today);` | Đảo ngược thứ tự tham số khiến `noticeDays = TODAY - oldCheckInDate` luôn ra **số âm** cho các đơn nhận phòng trong tương lai. Vì `noticeDays < 3`, mọi đơn đều bị tính mức phí cao nhất **25%** và lưu `notice_days` âm vào lịch sử. **Ví dụ:** Đơn `#5` (`checkInDate=2026-12-27`, `TODAY=2026-12-18`, báo trước 9 ngày) tính ra `noticeDays = -9` nên bị phạt 25% = `250.000` thay vì `0`; đơn `#6` (`12-22`, báo trước 4 ngày) tính ra `-4` nên bị phạt 25% = `412.500` thay vì 10% = `165.000`. | Đổi đúng thứ tự tham số thành `long noticeDays = ChronoUnit.DAYS.between(today, oldCheckInDate);` để tính đúng `checkInDate - TODAY`. |
| 3 | `BookingService.java` (dòng 201 và dòng 332 của diff): `booking.setChangeFee(booking.getChangeFee() + fee);` xuất hiện **2 lần** (một lần bên trong `calculateChangeFee`, một lần nữa trong `changeCheckInDate`) | Tổng `changeFee` của đơn bị cộng **gấp đôi** phí lần đổi dù trường `fee` trả về và dòng lịch sử chỉ ghi 1 lần. **Ví dụ:** Đơn `#6` (`roomCharge=1.650.000`, báo trước 4 ngày, phí 10% = `165.000`) sau khi đổi bị lưu `booking.changeFee = 330.000` thay vì `165.000`; đơn `#1` (phí 25% = `200.000`) bị lưu `changeFee = 400.000`. | Xoá dòng `booking.setChangeFee(booking.getChangeFee() + fee);` bên trong `calculateChangeFee` để hàm này chỉ tính và trả về `fee`, giữ lại duy nhất một chỗ cộng `changeFee` trong `changeCheckInDate`. |

---

## 6. Git, phạm vi sửa và build (mục 4.5)

Dán kết quả `git log --oneline`, `git diff --stat <commit đầu> HEAD`, `git status` và `npm run build` (trong `frontend/`). Ghi 1–2 câu nhận xét: có tệp nào bị sửa ngoài phạm vi không.

```text
$ git log --oneline
9351f2e (HEAD -> main) feat(frontend): add filters, check-in, date change history, room change, cancel, and daily report UI
6ca8a95 feat(backend): implement 4.1-4.3 booking rules, history, room change, and daily report
7967b76 docs: add agent conventions, business spec, and implementation plan
4428927 chore: import untouched starter-kit
(Sau khi commit submission.md sẽ có thêm 1 commit docs(submission) ở HEAD.)

$ git diff --stat 4428927 HEAD
 AGENTS.md                                          |  29 ++
 docs/plan.md                                       |  34 +++
 docs/spec.md                                       |  99 +++++++
 homenest-booking/backend/gradlew                   |   0
 .../com/homenest/controller/BookingController.java |  36 ++-
 .../com/homenest/controller/ReportController.java  |  23 ++
 .../java/com/homenest/dto/ChangeDateRequest.java   |   8 +
 .../java/com/homenest/dto/ChangeRoomRequest.java   |   8 +
 .../java/com/homenest/dto/DailyReportResponse.java |  34 +++
 .../com/homenest/model/DateChangeLog.java          |  51 ++++
 .../repository/DateChangeLogRepository.java        |   9 +
 .../java/com/homenest/service/BookingService.java  | 195 ++++++++++++-
 .../java/com/homenest/service/BookingServiceTest.java | 174 +++++++++++
 homenest-booking/frontend/src/App.jsx              | 325 ++++++++++++++++++++-
 homenest-booking/frontend/src/api/bookingsApi.js   |  41 ++-
 homenest-booking/frontend/src/styles.css           |  11 +-
 16 files changed, 1061 insertions(+), 16 deletions(-)

$ git status
On branch main
nothing to commit, working tree clean

$ cd homenest-booking/frontend && npm run build
> homenest-frontend@1.0.0 build
> vite build

vite v5.4.21 building for production...
✓ 32 modules transformed.
dist/index.html                   0.42 kB │ gzip:  0.29 kB
dist/assets/index-lpkYqqUO.css    1.52 kB │ gzip:  0.63 kB
dist/assets/index-BVvqxUHK.js   153.02 kB │ gzip: 48.77 kB
✓ built in 280ms

Nhận xét phạm vi sửa: Không có tệp nào bị sửa ngoài phạm vi. Các tệp gốc như database/init.sql và sample-agent.diff được giữ nguyên hoàn toàn; không commit .env, backend/build/, backend/.gradle/, frontend/node_modules/ hay frontend/dist/.
```
