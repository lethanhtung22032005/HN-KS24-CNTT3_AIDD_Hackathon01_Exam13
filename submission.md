# PHIẾU NỘP BÀI – HACKATHON 01

- **Mã đề:** 13
- **Họ và tên:** Lê Thanh Tùng
- **Lớp:** HN-KS24-CNTT3
- **Link repository GitHub:** https://github.com/lethanhtung22032005/HN-KS24-CNTT3_AIDD_Hackathon01_Exam13
- **Hệ điều hành:** Windows 11
- **Phiên bản Java, Node.js:** Java 17.0.21, Node.js v24.11.1

---

## 1. Tài liệu chuẩn bị trước khi giao việc cho agent (mục 4.5)

Ghi đường dẫn các tệp quy ước dự án, đặc tả và kế hoạch trong repository (giảng viên chấm trực tiếp trên các tệp này). Ghi rõ tệp và mục chứa quyết định của bạn về trường hợp gia hạn khi khu đã hết chỗ (mục 4.3):

```text
AGENTS.md  - quy ước dự án
SPEC.md    - đặc tả, trường hợp biên, phạm vi không làm; quyết định "gia hạn khi khu hết chỗ" nằm ở mục "Quy tắc tự quyết: gia hạn khi khu đã hết chỗ" (từ chối cả lần gia hạn bằng 409, không phí, không lịch sử)
PLAN.md    - kế hoạch chia bước, mỗi bước có cách kiểm
AGENT_PROMPTS.md - nhật ký các prompt đã gõ vào agent Antigravity (6 bước, gồm cả một lần gõ bị cắt phải gửi lại)
```

---

## 2. Bằng chứng chạy thật – mục 4.1 (Tìm tên khách, lọc loại khu, check-in)

Môi trường: init.sql gốc, TODAY=2026-12-15, mọi lệnh gọi theo thứ tự dưới đây trên cùng một lần chạy. Với lệnh liệt kê, dòng "ids" in cả id đơn lẫn id khu lồng nhau (cặp "đơn khu"): vd "8 3 22 2" = đơn #8 (khu 3), #22 (khu 2).

Ghi đầu vào và kết quả chạy thật: ca thành công và ca lỗi (VD: tìm `bui`, tìm có dấu cách ở đầu, loại khu sai, check-in chưa tới ngày, check-in đơn không tồn tại).

```shell
curl theo từng dòng "$ ..." trong kết quả (API: /api/bookings/{id}/check-in, /extend, /extensions, /check-out, /api/reports/monthly)
```

```text
$ GET bookings?q=bui  (ids)
  8 3 22 2 
$ GET bookings?q=%20Ly  (ids)
  11 4 12 4 
$ GET bookings?zoneType=QUIET&status=ACTIVE  (ids)
  6 4 8 3 
$ GET bookings?q=%20%20  (ids)
  1 1 2 3 3 5 4 5 5 2 6 4 7 1 8 3 9 6 10 2 11 4 12 4 13 3 14 5 15 1 16 2 17 6 18 4 19 3 20 2 21 1 22 2 
$ GET bookings?zoneType=abc
{"error":"Invalid zoneType filter"} -> HTTP 400
$ POST bookings/1/check-in 
{"booking":{"id":1,"endDate":"2026-12-19","bookingFee":600000,"deposit":300000,"status":"ACTIVE","extensionCount":0,"extensionFee":0,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null}} -> HTTP 200
$ POST bookings/4/check-in 
{"error":"Cannot check in outside the booking period"} -> HTTP 409
$ POST bookings/21/check-in 
{"error":"Cannot check in outside the booking period"} -> HTTP 409
$ POST bookings/3/check-in 
{"error":"Only RESERVED bookings can be checked in"} -> HTTP 409
$ POST bookings/999/check-in 
{"error":"Booking not found"} -> HTTP 404
```

---

## 3. Bằng chứng chạy thật – mục 4.2 (Gia hạn và lịch sử)

Ghi các ca: thêm 1–5 ngày, thêm từ 6 ngày, vượt hạn mức 20 ngày của khách, khách có đơn đã huỷ, gia hạn lần 4, số ngày thêm sai, đơn quá hạn, xem lịch sử.

```shell
curl theo từng dòng "$ ..." trong kết quả (API: /api/bookings/{id}/check-in, /extend, /extensions, /check-out, /api/reports/monthly)
```

```text
$ POST bookings/10/extend {"extraDays":8}
{"booking":{"id":10,"endDate":"2026-12-28","bookingFee":700000,"deposit":200000,"status":"ACTIVE","extensionCount":1,"extensionFee":710000,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null},"history":[{"id":1,"bookingId":10,"oldEndDate":"2026-12-20","newEndDate":"2026-12-28","extraDays":8,"fee":710000,"extendedOn":"2026-12-15"}],"fee":710000} -> HTTP 200
$ POST bookings/1/extend {"extraDays":6}
{"error":"Customer total active/reserved days cannot exceed 20"} -> HTTP 409
$ POST bookings/1/extend {"extraDays":5}
{"booking":{"id":1,"endDate":"2026-12-24","bookingFee":600000,"deposit":300000,"status":"ACTIVE","extensionCount":1,"extensionFee":600000,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null},"history":[{"id":2,"bookingId":1,"oldEndDate":"2026-12-19","newEndDate":"2026-12-24","extraDays":5,"fee":600000,"extendedOn":"2026-12-15"}],"fee":600000} -> HTTP 200
$ POST bookings/11/extend {"extraDays":8}
{"booking":{"id":11,"endDate":"2026-12-27","bookingFee":720000,"deposit":500000,"status":"RESERVED","extensionCount":1,"extensionFee":1278000,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null},"history":[{"id":3,"bookingId":11,"oldEndDate":"2026-12-19","newEndDate":"2026-12-27","extraDays":8,"fee":1278000,"extendedOn":"2026-12-15"}],"fee":1278000} -> HTTP 200
$ POST bookings/2/extend {"extraDays":0}
{"error":"extraDays must be an integer between 1 and 10"} -> HTTP 400
$ POST bookings/2/extend {"extraDays":11}
{"error":"extraDays must be an integer between 1 and 10"} -> HTTP 400
$ POST bookings/2/extend {"extraDays":2.5}
{"error":"extraDays must be an integer between 1 and 10"} -> HTTP 400
$ POST bookings/2/extend {"extraDays":"3"}
{"error":"extraDays must be an integer between 1 and 10"} -> HTTP 400
$ POST bookings/2/extend {}
{"error":"extraDays must be an integer between 1 and 10"} -> HTTP 400
$ POST bookings/5/extend {"extraDays":1}
{"error":"Cannot extend a booking whose endDate is before today"} -> HTTP 409
$ POST bookings/13/extend {"extraDays":1}
{"error":"Only RESERVED or ACTIVE bookings can be extended"} -> HTTP 409
$ POST bookings/999/extend {"extraDays":1}
{"error":"Booking not found"} -> HTTP 404
$ POST bookings/9/extend {"extraDays":1}
{"error":"A booking can be extended at most 3 times"} -> HTTP 409
$ POST bookings/3/extend {"extraDays":2}
{"error":"The zone has no free seat on at least one added day"} -> HTTP 409
$ GET bookings/3/extensions
{"history":[]} -> HTTP 200
$ POST bookings/3/extend {"extraDays":1}
{"booking":{"id":3,"endDate":"2026-12-17","bookingFee":2100000,"deposit":800000,"status":"ACTIVE","extensionCount":1,"extensionFee":300000,"overstayFee":0,"cardFee":0,"refundAmount":0,"extraCharge":0,"checkoutDate":null},"history":[{"id":4,"bookingId":3,"oldEndDate":"2026-12-16","newEndDate":"2026-12-17","extraDays":1,"fee":300000,"extendedOn":"2026-12-15"}],"fee":300000} -> HTTP 200
$ GET bookings/10/extensions
{"history":[{"id":1,"bookingId":10,"oldEndDate":"2026-12-20","newEndDate":"2026-12-28","extraDays":8,"fee":710000,"extendedOn":"2026-12-15"}]} -> HTTP 200
$ mysql: select * from booking_extensions
id	booking_id	extended_on	extra_days	fee	new_end_date	old_end_date
1	10	2026-12-15	8	710000	2026-12-28	2026-12-20
2	1	2026-12-15	5	600000	2026-12-24	2026-12-19
3	11	2026-12-15	8	1278000	2026-12-27	2026-12-19
4	3	2026-12-15	1	300000	2026-12-17	2026-12-16
id	daily_rate
1	120000
2	100000
3	150000
4	180000
5	300000
6	250000
```

---

## 4. Bằng chứng chạy thật – mục 4.3 (Trả chỗ và báo cáo)

Ghi chú: ca "gia hạn khi khu hết chỗ" (#3 +2 ngày → 409, lịch sử rỗng; #3 +1 ngày → 200, phí 300.000) nằm ở mục 3 ngay trên. Giao diện (do agent Antigravity viết) cũng đã chạy thật bằng Playwright: lọc QUIET+ACTIVE → #6,#8; tìm "ly" → #11,#12; Check-in #4 báo lỗi 409; gia hạn #8 +1 → phí 150.000, lịch sử #10 vẫn còn sau khi tải lại trang; trả chỗ #10 mất thẻ → hoàn cọc 0, #3 trả thẻ → hoàn 800.000; báo cáo 2026-11 = 4 đơn, 4.190.000; Console không lỗi.

Ghi các ca: quá hạn 1–3 ngày, quá hạn từ 4 ngày (chạm trần 3 ngày), mất thẻ, thiếu `cardReturned`, trả chỗ đơn chưa check-in, gia hạn khi khu đã hết chỗ (theo quyết định của bạn), báo cáo một tháng, báo cáo sai tham số.

```shell
curl theo từng dòng "$ ..." trong kết quả (API: /api/bookings/{id}/check-in, /extend, /extensions, /check-out, /api/reports/monthly)
```

```text
$ POST bookings/5/check-out {"cardReturned":true}
{"booking":{"id":5,"endDate":"2026-12-14","bookingFee":700000,"deposit":200000,"status":"COMPLETED","extensionCount":0,"extensionFee":0,"overstayFee":100000,"cardFee":0,"refundAmount":100000,"extraCharge":0,"checkoutDate":"2026-12-15"}} -> HTTP 200
$ POST bookings/6/check-out {"cardReturned":false}
{"booking":{"id":6,"endDate":"2026-12-10","bookingFee":1800000,"deposit":500000,"status":"COMPLETED","extensionCount":0,"extensionFee":0,"overstayFee":540000,"cardFee":200000,"refundAmount":0,"extraCharge":240000,"checkoutDate":"2026-12-15"}} -> HTTP 200
$ POST bookings/8/check-out {"cardReturned":false}
{"booking":{"id":8,"endDate":"2026-12-15","bookingFee":600000,"deposit":400000,"status":"COMPLETED","extensionCount":0,"extensionFee":0,"overstayFee":0,"cardFee":200000,"refundAmount":200000,"extraCharge":0,"checkoutDate":"2026-12-15"}} -> HTTP 200
$ POST bookings/10/check-out {}
{"error":"cardReturned is required and must be a boolean"} -> HTTP 400
$ POST bookings/10/check-out {"cardReturned":"abc"}
{"error":"cardReturned must be a boolean (true or false)"} -> HTTP 400
$ POST bookings/2/check-out {"cardReturned":true}
{"error":"Only ACTIVE bookings can be checked out"} -> HTTP 409
$ POST bookings/5/check-out {"cardReturned":true}
{"error":"Only ACTIVE bookings can be checked out"} -> HTTP 409
$ POST bookings/999/check-out {"cardReturned":true}
{"error":"Booking not found"} -> HTTP 404
$ POST bookings/5/extend {"extraDays":1}
{"error":"Only RESERVED or ACTIVE bookings can be extended"} -> HTTP 409
$ POST bookings/5/check-in 
{"error":"Only RESERVED bookings can be checked in"} -> HTTP 409
$ GET reports/monthly?month=2026-11
{"month":"2026-11","groups":[{"zoneType":"OPEN","bookingCount":2,"revenue":1340000},{"zoneType":"QUIET","bookingCount":1,"revenue":750000},{"zoneType":"PRIVATE","bookingCount":1,"revenue":2100000}],"totalBookings":4,"totalRevenue":4190000} -> HTTP 200
$ GET reports/monthly?month=2026-13
{"error":"month is not a valid calendar month"} -> HTTP 400
$ GET reports/monthly
{"error":"month must be in YYYY-MM format"} -> HTTP 400
```

---

## 5. Phản biện mã agent – mục 4.4 (`sample-agent.diff`)

| STT | Đoạn mã lỗi | Hậu quả khi chạy thật (ví dụ bằng dữ liệu mẫu) | Cách sửa đúng |
|---|---|---|---|
| 1 | `BookingService.calculateExtensionFee`: `zone.setDailyRate((int) Math.round(zone.getDailyRate() * 0.7));` rồi `fee += zone.getDailyRate() * (extraDays - 5)` | Hàm ghi đè giá ngày của khu; entity `Zone` đang được quản lý trong `@Transactional` nên giá mới bị lưu xuống MySQL. Vd #10 (Open Hall B, 100.000/ngày) thêm 8 ngày: phí 710.000 đúng, nhưng giá ngày Open Hall B tụt thành 70.000 vĩnh viễn; đơn tạo sau đó và các lần gia hạn sau tính sai (vd #10 thêm tiếp 5 ngày chỉ thu 350.000 thay vì 500.000). Vi phạm "gia hạn không được làm thay đổi giá ngày của khu". | Không sửa `Zone`: dùng biến cục bộ `int rate = zone.getDailyRate();`, phí = `rate*min(n,5)` + `round(rate*0.7*(n-5))` (như `calculateExtensionFee(int dailyRate, int extraDays)` trong bài này). |
| 2 | `BookingRepository.findByCustomerNameAndStatusNot(name, COMPLETED)` dùng trong `heldDaysOfOtherBookings` | Chỉ loại COMPLETED nên đơn CANCELLED vẫn bị cộng vào hạn mức 20 ngày. Vd Ly Hoang Yen: #11 (4 ngày) thêm 8 ngày phải là 4+8=12 → được; mã lỗi cộng thêm #12 đã huỷ (12 ngày) = 24 → trả 409 sai. | Chỉ cộng đơn RESERVED/ACTIVE: `findByStatusIn([RESERVED, ACTIVE])` rồi lọc `customerName.equals(...)` trong Java (so khớp của MySQL không phân biệt hoa thường). |
| 3 | `int heldDays = heldDaysOfOtherBookings(booking) + lengthOf(booking.getStartDate(), newEndDate);` | Truy vấn theo tên khách không loại chính đơn đang gia hạn, nên đơn bị đếm hai lần (một lần theo kỳ cũ trong "đơn khác", một lần theo kỳ mới). Vd Nguyen Minh Anh: #1 (5 ngày) thêm 5 ngày phải được (10 + 10 = 20) nhưng mã lỗi tính 5 + 10 + 10 = 25 → 409 sai. | Loại chính đơn khỏi tổng: `.filter(o -> !o.getId().equals(booking.getId()))`, rồi cộng một lần số ngày theo `newEndDate`. |

---

## 6. Git, phạm vi sửa và build (mục 4.5)

Dán kết quả `git log --oneline`, `git diff --stat <commit đầu> HEAD`, `git status` và `npm run build` (trong `frontend/`). Ghi 1–2 câu nhận xét: có tệp nào bị sửa ngoài phạm vi không.

```text
$ git log --oneline
b15edbc docs: submission evidence and agent code review
28c4cc4 docs: log of prompts given to the Antigravity agent
3cf6cc6 feat(4.3 ui): check-out and monthly report (Antigravity agent, step 7)
6b2ad2a feat(4.3): check-out and monthly report (Antigravity agent, step 6)
b205876 feat(4.2 ui): extend and extension history (Antigravity agent, step 5)
f4a0950 feat(4.2): extension endpoint, fee, booking_extensions history (Antigravity agent, step 4)
7c98df9 feat(4.1 ui): zoneType filter and check-in button (Antigravity agent, step 3)
5618e37 feat(4.1): name search, zoneType filter, check-in (Antigravity agent, step 2)
b506721 docs: project conventions, spec and plan
53daee5 chore: initial starter-kit (unmodified)

$ git diff --stat 53daee5 HEAD
 AGENTS.md                                          |  28 +++
 AGENT_PROMPTS.md                                   |  23 ++
 PLAN.md                                            |  17 ++
 SPEC.md                                            |  62 +++++
 .../com/deskhub/controller/BookingController.java  |  30 ++-
 .../com/deskhub/controller/ReportController.java   |  23 ++
 .../main/java/com/deskhub/dto/CheckOutRequest.java |  10 +
 .../java/com/deskhub/dto/ExtendBookingRequest.java |  10 +
 .../main/java/com/deskhub/model/ExtensionLog.java  |  51 ++++
 .../com/deskhub/repository/BookingRepository.java  |   2 +
 .../deskhub/repository/ExtensionLogRepository.java |   9 +
 .../java/com/deskhub/service/BookingService.java   | 199 +++++++++++++++-
 .../java/com/deskhub/service/ReportService.java    |  82 +++++++
 deskhub-booking/frontend/src/App.jsx               | 256 ++++++++++++++++++++-
 deskhub-booking/frontend/src/api/bookingsApi.js    |  42 +++-
 deskhub-booking/frontend/src/styles.css            |  32 +++
 submission.md                                      | 127 ++++++++--
 17 files changed, 975 insertions(+), 28 deletions(-)

$ git status
(sạch)

$ npm run build  (frontend/)
dist/index.html                   0.42 kB │ gzip:  0.28 kB
dist/assets/index-vZ7RvvHr.css    1.48 kB │ gzip:  0.63 kB
dist/assets/index-DrQ1ydxi.js   151.67 kB │ gzip: 48.56 kB
✓ built in 708ms

$ git ls-files | grep -E "\.env$|build/|node_modules|dist/"
(không có tệp nào)

Nhận xét: (thêm 1 dòng favicon trong frontend/index.html do tôi tự sửa để Console không có lỗi 404)  chỉ sửa BookingController/BookingService/BookingRepository, thêm DTO/model/repository/service/controller mới và frontend App.jsx, bookingsApi.js, styles.css; thêm tài liệu AGENTS/SPEC/PLAN/AGENT_PROMPTS. init.sql, sample-agent.diff, .env.example, package-lock.json và mọi tệp có sẵn khác không bị sửa. Ghi chú: log/diff lấy trước commit cuối chỉ cập nhật phần này của submission.md.
```
