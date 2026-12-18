# Đặc tả deskhub-booking (mục 4.1 – 4.4)

Quy ước chung: xem `AGENTS.md`. TODAY = `getToday()` (mẫu 2026-12-15). Kỳ thuê gồm cả hai đầu; số ngày = end − start + 1.
Lỗi: `{ "error": "..." }`. Thứ tự: 400 → 404 → 409 (trạng thái trước, quy tắc sau).

## 4.1 Tìm tên, lọc loại khu, check-in

### `GET /api/bookings?status=&zoneType=&q=` → `{ "bookings": [...] }` (tăng dần theo id)
- `q`: bỏ dấu cách hai đầu, so khớp *chứa*, không phân biệt hoa thường. Rỗng/toàn dấu cách → không lọc.
- `zoneType`: đúng một trong `OPEN`, `QUIET`, `PRIVATE`; khác → 400. Rỗng (tham số có nhưng trống) → không lọc. Ghép AND với `status`, `q`.
- Ca kiểm: `q=bui` → #8, #22; `q=%20Ly` → #11, #12; `zoneType=QUIET&status=ACTIVE` → #6, #8; `zoneType=abc` → 400; `q=%20%20` → cả 22 đơn.

### `POST /api/bookings/{id}/check-in` → `{ "booking": {...} }`
- Không có đơn → 404. Trạng thái ≠ RESERVED → 409. TODAY ngoài [startDate, endDate] → 409. Ngược lại: ACTIVE.
- Biên: TODAY = startDate hoặc = endDate vẫn được. #1 → 200; #4 (start 12-18) → 409; #21 (end 12-13) → 409; #3 (ACTIVE) → 409; #999 → 404.

## 4.2 Gia hạn và lịch sử

### `POST /api/bookings/{id}/extend` body `{ "extraDays": n }` → `{ "booking", "fee", "history": [...] }`
Kiểm tra theo thứ tự:
1. `extraDays` phải là số nguyên JSON 1..10. Thiếu, chuỗi (`"3"`), thập phân (`2.5`, kể cả `3.0`), <1, >10, body hỏng → 400.
2. Không có đơn → 404.
3. Trạng thái không phải RESERVED/ACTIVE → 409 (COMPLETED, CANCELLED).
4. `endDate < TODAY` → 409 (phải trả chỗ). `endDate == TODAY` vẫn được.
5. `extensionCount >= 3` → 409 (lần 4).
6. Hạn mức khách: tổng số ngày của mọi đơn RESERVED/ACTIVE của cùng khách (không tính CANCELLED/COMPLETED), *loại chính đơn này ra*, cộng số ngày đơn này theo `endDate` mới (`newEnd − start + 1`). Tổng > 20 → 409; = 20 được. Đơn này chỉ được tính một lần.
7. Khu hết chỗ ở ngày thêm → 409 (xem "Quy tắc tự quyết").
- `newEnd = endDate + extraDays`. Giới hạn 14 ngày KHÔNG áp dụng.
- Phí = `rate × min(n,5)` + `round_half_up(rate × 0.7 × max(n−5,0))`, rate = `zone.dailyRate` đọc từ CSDL, TUYỆT ĐỐI không ghi lại `Zone`.
- Thành công (một transaction): đổi `endDate`, `extensionCount+1`, `extensionFee += fee`, thêm một dòng `booking_extensions(booking_id, old_end_date, new_end_date, extra_days, fee, extended_on=TODAY)`.
- Ca kiểm (init.sql gốc): #10 +8 → fee 710.000; #10 +5 → 500.000; #10 +6 → 570.000; #1 +5 → OK (10+10=20); #1 +6 → 409 (21); #11 +8 → OK (4+8=12, #12 đã huỷ không cộng); #9 (đã 3 lần) +1 → 409; #5 (end 12-14 < TODAY) → 409; #13 → 409; extraDays=0, 11, 2.5, "3", thiếu → 400; #999 → 404; #8 (end = TODAY) +1 → OK.

### `GET /api/bookings/{id}/extensions` → `{ "history": [...] }` (id tăng dần). Không có đơn → 404. Đọc từ MySQL nên tải lại trang vẫn còn.

## 4.3 Trả chỗ và báo cáo

### `POST /api/bookings/{id}/check-out` body `{ "cardReturned": true|false }` → `{ "booking": {...} }`
1. `cardReturned` bắt buộc, phải là boolean JSON `true`/`false` (chấp nhận chuỗi `"true"`/`"false"`); thiếu, `"abc"`, số, null, body hỏng → 400.
2. Không có đơn → 404. Trạng thái ≠ ACTIVE → 409 (RESERVED, COMPLETED, CANCELLED).
3. `overdueDays = max(0, TODAY − endDate)`; `overstayFee = dailyRate × min(overdueDays, 3)`; `cardFee = cardReturned ? 0 : 200000`; `T = overstayFee + cardFee`.
4. `deposit ≥ T` → `refundAmount = deposit − T`, `extraCharge = 0`; ngược lại `extraCharge = T − deposit`, `refundAmount = 0`. `deposit` là cọc đã lưu trên đơn.
5. Ghi `overstayFee, cardFee, refundAmount, extraCharge`, `status=COMPLETED`, `checkoutDate=TODAY`. Trả trước hạn: quá hạn 0, không hoàn tiền ngày chưa ngồi.
- Ca kiểm: #5 trả thẻ → overstay 100.000, hoàn 100.000; #8 trả thẻ (quá hạn 0) → hoàn 400.000; #6 mất thẻ (quá hạn 5 → tính 3) → T = 740.000, thu thêm 240.000; #8 mất thẻ → T = 200.000, hoàn 200.000; thiếu cardReturned / "abc" → 400; #1 (RESERVED) → 409; đơn đã COMPLETED → 409 và không check-in/gia hạn được nữa.

### `GET /api/reports/monthly?month=YYYY-MM` → `{ "month", "groups":[{"zoneType","bookingCount","revenue"} x3 theo thứ tự OPEN,QUIET,PRIVATE], "totalBookings", "totalRevenue" }`
- `month` thiếu / sai dạng / tháng không tồn tại (`2026-13`, `2026-00`) → 400.
- Chỉ đơn COMPLETED có `checkout_date` trong tháng (không xét ngày thuê). Doanh thu đơn = `bookingFee + extensionFee + overstayFee + cardFee`. Nhóm trống ghi 0.
- Ca kiểm `2026-11`: OPEN 2 đơn 1.340.000; QUIET 1 đơn 750.000; PRIVATE 1 đơn 2.100.000; tổng 4 đơn 4.190.000. `2026-01` → toàn 0.

## Quy tắc tự quyết: gia hạn khi khu đã hết chỗ
- **Câu hỏi**: khi một ngày được thêm (từ `endDate+1` đến `newEnd`) đã bị các đơn khác (RESERVED/ACTIVE) giữ kín `seatCount` chỗ của khu thì làm gì?
- **Quyết định**: *từ chối toàn bộ lần gia hạn bằng 409*, không gia hạn một phần. Khi bị từ chối: không đổi `endDate`, không tăng `extensionCount`, không tính phí, không ghi lịch sử. Một ngày "kín" khi số đơn RESERVED/ACTIVE *khác chính đơn này* có kỳ thuê chứa ngày đó ≥ `seatCount`. Chỉ xét các ngày thêm (các ngày gốc đơn đã giữ sẵn).
- **Lý do**: cùng nguyên tắc với tạo đơn (khu hết chỗ → 409), không bao giờ vượt `seatCount`; không phải đoán khách muốn gia hạn ngắn hơn; không có tiền/lịch sử nửa vời, nên dễ kiểm và dễ hoàn tác. Khách muốn thì gửi lại `extraDays` nhỏ hơn.
- **Ca kiểm**: #3 (Private Booth 1, 1 chỗ, hết 12-16) thêm 2 ngày → 12-17, 12-18; #4 giữ chỗ 12-18..12-22 nên 12-18 kín → 409, đơn #3 giữ nguyên, lịch sử rỗng. #3 thêm 1 ngày (12-17 còn trống) → 200, fee = 1 × dailyRate.

## 4.4 Phản biện `sample-agent.diff`
Điền vào `submission.md` mục 5 (3 lỗi, mỗi lỗi: đoạn mã, hậu quả có ví dụ, cách sửa). Không sửa tệp diff.

## Phạm vi KHÔNG làm
- Không đăng nhập/phân quyền, không phân trang, không sửa/xoá/huỷ đơn (ngoài check-in, gia hạn, trả chỗ), không đổi kỳ thuê gốc, không hoàn tiền gia hạn, không tính trả sớm.
- Không CRUD khu. Không sửa cấu trúc bảng `zones`, `bookings` (chỉ thêm bảng `booking_extensions`).
- Không khoá đồng thời (concurrency) nâng cao; một transaction cho mỗi thao tác là đủ.
