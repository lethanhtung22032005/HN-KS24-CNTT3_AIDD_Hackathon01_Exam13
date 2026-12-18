# Kế hoạch (mỗi bước nhỏ, có cách kiểm, có commit)

Quy trình mỗi bước: giao việc cho agent (kèm `AGENTS.md` + mục liên quan của `SPEC.md`) → chạy thật → `git diff --stat` → commit.
Reset dữ liệu mẫu trước khi kiểm: dừng Backend → `init.sql` → bật Backend.

| # | Bước | Tệp được chạm | Cách kiểm | Commit |
|---|------|---------------|-----------|--------|
| 0 | Starter-kit nguyên bản | — | `git log` có commit đầu | `chore: initial starter-kit` |
| 1 | Viết `AGENTS.md`, `SPEC.md`, `PLAN.md` (gồm quyết định hết chỗ) | 3 tệp tài liệu | Đọc lại, đối chiếu đề | `docs: conventions, spec, plan` |
| 2 | 4.1 Backend: sửa `q`, thêm `zoneType`, check-in | `BookingController`, `BookingService` | curl: `q=bui`→#8,#22; `q=%20Ly`→#11,#12; `zoneType=QUIET&status=ACTIVE`→#6,#8; `zoneType=x`→400; check-in #1 200, #4/#21/#3 409, #999 404 | `feat: 4.1 ...` |
| 3 | 4.1 Giao diện: ô loại khu, nút Check-in | `App.jsx`, `bookingsApi.js`, `styles.css` | `npm run build`; bấm Check-in trên UI, tải lại vẫn ACTIVE | cùng commit hoặc riêng |
| 4 | 4.2 Backend: entity/bảng `booking_extensions`, `/extend`, `/extensions`, chặn hết chỗ | `model/ExtensionLog`, `repository/ExtensionLogRepository`, `dto/ExtendBookingRequest`, controller, service | curl theo ca kiểm 4.2 + 4.3 hết chỗ; `select * from booking_extensions`; `zones.daily_rate` không đổi | `feat: 4.2 ...` |
| 5 | 4.2 Giao diện: nút Gia hạn, xem lịch sử | frontend | gia hạn trên UI, tải lại vẫn thấy lịch sử | `feat: 4.2 ui` |
| 6 | 4.3 Backend: `/check-out`, `/reports/monthly` | dto, controller, service, `ReportService` | curl theo ca kiểm 4.3; báo cáo `2026-11` = 4 đơn 4.190.000; `2026-13` → 400 | `feat: 4.3 ...` |
| 7 | 4.3 Giao diện: nút Trả chỗ, báo cáo tháng | frontend | thao tác UI; tải lại dữ liệu còn | `feat: 4.3 ui` |
| 8 | Phản biện `sample-agent.diff` | `submission.md` | đối chiếu từng lỗi bằng cách tái hiện logic với dữ liệu mẫu | cùng commit cuối |
| 9 | Hoàn thiện: chạy lại bằng chứng trên `init.sql` gốc, `npm run build`, `git status` sạch | `submission.md` | số liệu trong `submission.md` do chính mã tạo ra | `docs: submission` |
