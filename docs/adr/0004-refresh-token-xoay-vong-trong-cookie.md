# 0004. Refresh token: chuỗi ngẫu nhiên, lưu bản băm, xoay vòng, gửi qua cookie HttpOnly

- Trạng thái: **Đã chấp nhận** (Trường, 2026-12-13)
- Ngày: 2026-12-13
- Liên quan: US-04, US-05, US-06, US-07, NFR-01

## Bối cảnh

Access token chỉ sống 15 phút, nên cần refresh token sống lâu (7 ngày) để không bắt đăng nhập lại.
Refresh token sống lâu nên là mục tiêu đánh cắp chính. Yêu cầu: phát hiện token bị đánh cắp (US-05), xem và thu hồi
từng phiên (US-07).

## Các phương án đã cân nhắc

**Dạng token**

| Phương án | Ưu | Nhược |
|---|---|---|
| A. Refresh token cũng là JWT | Không cần lưu | Không thu hồi được, không phát hiện dùng lại |
| **B. Chuỗi ngẫu nhiên 256 bit, DB chỉ lưu SHA-256** | Thu hồi được; lộ DB cũng không dùng được token | Mỗi lần refresh phải truy vấn DB (chấp nhận được: 15 phút một lần) |

**Cách gửi cho client**

| Phương án | Ưu | Nhược |
|---|---|---|
| A. Trả trong body, client tự lưu (localStorage) | Dễ dùng cho mọi loại client | Bị lấy cắp nếu trang dính XSS |
| **B. Cookie `HttpOnly; Secure; SameSite=Strict; Path=/api/v1/auth`** | JavaScript không đọc được → XSS không lấy được; chỉ gửi tới endpoint auth | Client phải cùng site với API; app mobile cần xử lý cookie |

## Quyết định

- Dạng **B**: chuỗi ngẫu nhiên, lưu băm SHA-256 (đủ an toàn vì token ngẫu nhiên 256 bit, không cần bcrypt như mật khẩu).
- Gửi bằng cookie **B**.
- **Xoay vòng**: mỗi lần refresh, token cũ bị thu hồi, sinh token mới cùng `family_id` (một family = một phiên).
- **Phát hiện dùng lại**: nếu token đã bị thu hồi được gửi lại → thu hồi cả family, ghi nhật ký bảo mật.
- Khi refresh, khoá dòng trong DB (`SELECT … FOR UPDATE`) để hai request đồng thời không cùng xoay một token.

## Hệ quả

- Tốt: token bị đánh cắp sẽ bị phát hiện ngay khi một trong hai bên (chủ thật hoặc kẻ gian) dùng lại; quản lý phiên theo family.
- Xấu: nếu client gửi hai request refresh gần như cùng lúc (ví dụ hai tab), request thứ hai bị coi là dùng lại và đăng xuất cả phiên.
  Chấp nhận cho v0.1; nếu gặp thực tế sẽ cân nhắc "khoảng ân hạn" vài giây trong một ADR mới.
- Rủi ro: cookie `SameSite=Strict` không hợp với frontend khác site → ghi rõ trong README; app mobile tính sau (ngoài phạm vi v0.1).

## Bổ sung

- **2026-12-13 (từ threat model, đã duyệt — TQ2):** mỗi phiên có **hạn tuyệt đối 30 ngày** tính từ lúc đăng nhập (BR-09),
  lưu ở `sessions.expires_at`. Xoay vòng không gia hạn quá mốc này; refresh token mới có hạn = min(now + 7 ngày, hạn phiên).
  Lý do: phiên bị đánh cắp mà không bị phát hiện (kẻ gian refresh đều đặn) không thể sống mãi.
