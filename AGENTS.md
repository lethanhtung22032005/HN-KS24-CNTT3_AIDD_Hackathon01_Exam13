# Quy ước dự án deskhub-booking (dành cho agent)

## Công nghệ
- Backend: Java 17, Spring Boot 3.3, Spring Data JPA, MySQL 8, Gradle (chỉ dùng `gradlew`), cổng 8080. Chạy từ thư mục `deskhub-booking/backend/` (vì `application.properties` đọc `../.env`).
- Frontend: React 18 + Vite, cổng 5173, proxy `/api` sang 8080. Không thêm thư viện mới.

## Quy tắc bắt buộc
1. Tên tệp, lớp, biến, hàm, bảng, cột mới: tiếng Anh có nghĩa (VD `ExtensionLog`, bảng `booking_extensions`).
2. TODAY lấy từ `BookingService.getToday()` (cấu hình `deskhub.today` ← `DESKHUB_TODAY`). Cấm hard-code `2026-12-15`, cấm sửa `.env` ngoài `DB_PASSWORD`.
3. Cấm hard-code id, ngày, số tiền của dữ liệu mẫu. Mọi số tiền lấy từ `zones.daily_rate` / `bookings.deposit` trong CSDL. Chấm bài chạy trên bộ dữ liệu khác.
4. Tiền là số nguyên VND. Phí 70% làm tròn half-up đến đồng, tính trên tổng (không làm tròn từng ngày).
5. Lỗi luôn dạng `{ "error": "..." }` bằng `ApiException` + `GlobalExceptionHandler` sẵn có: 400 dữ liệu sai, 404 không tìm thấy, 409 vi phạm trạng thái/quy tắc.
6. Thứ tự kiểm tra khi có nhiều lỗi: 400 (dữ liệu vào) → 404 (không có đơn) → 409 (trạng thái, rồi quy tắc).
7. Giữ chỗ chỉ gồm RESERVED, ACTIVE. Cùng khách = `customerName` khớp chính xác (so sánh trong Java bằng `equals`, KHÔNG dùng so sánh của MySQL vì collation không phân biệt hoa thường).
8. Cấm thay đổi `Zone` (giá ngày, cọc, số chỗ) trong mọi nghiệp vụ đơn. Không gọi `zone.setXxx`.
9. Giao diện: văn bản tiếng Việt, mọi dữ liệu đọc từ API (tải lại trang vẫn còn), không lỗi đỏ ở Console.

## Không được làm
- Không sửa `database/init.sql`, `sample-agent.diff`, `.env.example`, `DESKHUB_TODAY`.
- Không làm hỏng chức năng có sẵn: `GET /api/zones`, `GET /api/bookings`, `POST /api/bookings`, chặn khu hết chỗ, lọc trạng thái, form tạo đơn.
- Không commit `.env`, `backend/build/`, `backend/.gradle/`, `frontend/node_modules/`, `frontend/dist/`.
- Không sửa lan: mỗi bước chỉ chạm các tệp thuộc phạm vi bước đó (xem `PLAN.md`).

## Cách kiểm chứng (bắt buộc chạy thật, không tin lời báo cáo của agent)
- Reset dữ liệu: dừng Backend → nạp `init.sql` → bật Backend (`.\gradlew.bat bootRun` trong `backend/`).
- Gọi API bằng `curl.exe`, ghi mã HTTP + body; so với ví dụ trong `SPEC.md`.
- Frontend: `npm run build` không lỗi; thao tác trên giao diện, tải lại trang dữ liệu vẫn còn.
- Sau mỗi bước: `git diff --stat` chỉ gồm tệp thuộc phạm vi bước đó, rồi commit.
