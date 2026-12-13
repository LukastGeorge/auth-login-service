# 0003. Access token: JWT ký RS256, công bố khoá qua JWKS

- Trạng thái: **Đã chấp nhận** (Trường, 2026-12-13)
- Ngày: 2026-12-13
- Liên quan: US-03, US-18, NFR-10

## Bối cảnh

Mỗi request của người dùng cần chứng minh danh tính. Dịch vụ khác phải tự kiểm token mà không gọi lại
auth server (US-18), và kiểm token không được truy vấn database (NFR-10).

## Các phương án đã cân nhắc

| Phương án | Ưu | Nhược |
|---|---|---|
| A. Token ngẫu nhiên (opaque) + endpoint kiểm tra (introspection) | Thu hồi tức thì | Mỗi request phải hỏi auth server/DB → vi phạm NFR-10, US-18 |
| B. JWT ký **HS256** (khoá bí mật dùng chung) | Đơn giản | Ai kiểm được token thì cũng **ký được** token → không thể đưa khoá cho dịch vụ khác |
| **C. JWT ký RS256** (khoá riêng ký, khoá công khai kiểm) + JWKS | Dịch vụ khác chỉ cần khoá công khai; xoay khoá bằng `kid` | Không thu hồi tức thì được; phải quản lý cặp khoá |

## Quyết định

**C.** Access token sống 15 phút (BR-03), gồm các claim `iss`, `sub` (id người dùng), `roles`, `iat`, `exp`, `jti`.
Dùng `NimbusJwtEncoder/NimbusJwtDecoder` có sẵn trong Spring Security, **không thêm thư viện JWT riêng** (như jjwt).
Khoá công khai công bố tại `/.well-known/jwks.json`. Khoá riêng: môi trường dev tự sinh khi khởi động; môi trường khác
đọc từ biến môi trường/tệp gắn vào container, không bao giờ nằm trong repo.

## Hệ quả

- Tốt: kiểm token nhanh, không cần DB; dịch vụ khác tích hợp dễ.
- Xấu: token đã phát vẫn dùng được tới khi hết hạn dù người dùng đã bị khoá/đăng xuất (đã ghi ở NFR-07).
  Giảm bằng thời hạn ngắn 15 phút.
- Rủi ro: lộ khoá riêng = kẻ tấn công tự ký được token → khoá riêng chỉ nằm trong biến môi trường/secret, quét gitleaks trong CI,
  hỗ trợ nhiều `kid` để thay khoá mà không làm hỏng token đang dùng.

## Bổ sung

- **2026-12-13 (đã chấp nhận cùng `03-design.md` Phần 3):** thêm claim `sid` (id phiên trong bảng `sessions`) để biết
  access token thuộc phiên nào — cần cho "đổi mật khẩu giữ phiên hiện tại" (AC-10.1) và đánh dấu "phiên hiện tại" (AC-07.1).
  Không đổi quyết định chính.
