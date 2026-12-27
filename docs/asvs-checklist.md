# Đối chiếu OWASP ASVS 5.0, cấp L1

- Ngày: 2026-12-26 · Phạm vi: v0.1, ba chương *Authentication* (V6), *Session Management* (V7), *Self-contained Tokens* (V9)
- Nguồn: [ASVS 5.0.0](https://github.com/OWASP/ASVS/tree/v5.0.0). Nội dung dưới đây tóm tắt bằng tiếng Việt, bản gốc mới là chuẩn.
- Tự đánh giá, chưa có bên thứ ba kiểm lại.

**Kết quả: 23 mục, 18 đạt, 2 đạt một phần, 1 chưa đạt, 2 không áp dụng.** Các chương khác của ASVS chưa đối chiếu.

✅ đạt · 🟡 đạt một phần · ❌ chưa đạt · ➖ không áp dụng

## V6 Authentication

| Mục | Yêu cầu | | Bằng chứng |
|---|---|---|---|
| 6.1.1 | Tài liệu nêu cách chống dò mật khẩu và chống cố tình khoá tài khoản người khác | ✅ | [02-requirements.md](02-requirements.md) BR-05, BR-06; [threat-model.md](threat-model.md) |
| 6.2.1 | Mật khẩu từ 8 ký tự | ✅ | [ValidPassword](../src/main/java/com/authserver/common/validation/ValidPassword.java), [RegisterTests](../src/test/java/com/authserver/auth/RegisterTests.java) |
| 6.2.2 | Người dùng đổi được mật khẩu | ✅ | [PasswordTests](../src/test/java/com/authserver/password/PasswordTests.java) |
| 6.2.3 | Đổi mật khẩu phải nhập mật khẩu hiện tại | ✅ | [PasswordService](../src/main/java/com/authserver/password/PasswordService.java) `change` |
| 6.2.4 | Chặn ít nhất 3000 mật khẩu phổ biến nhất | ❌ | Chưa làm, yêu cầu v0.1 không có. Mới chặn mật khẩu trùng email |
| 6.2.5 | Không bắt buộc có chữ hoa, số, ký tự đặc biệt | ✅ | [ValidPassword](../src/main/java/com/authserver/common/validation/ValidPassword.java) chỉ kiểm độ dài |
| 6.2.6 | Ô nhập mật khẩu được che | ➖ | Không có frontend |
| 6.2.7 | Cho dán mật khẩu, dùng trình quản lý mật khẩu | ➖ | Không có frontend |
| 6.2.8 | Kiểm mật khẩu đúng như người dùng gửi, không cắt bớt | ✅ | Quá 72 byte (giới hạn của bcrypt) thì từ chối thay vì âm thầm cắt |
| 6.3.1 | Có biện pháp chống dò mật khẩu đúng như tài liệu | ✅ | [LockoutTests](../src/test/java/com/authserver/auth/LockoutTests.java), [RateLimitTests](../src/test/java/com/authserver/ratelimit/RateLimitTests.java) |
| 6.3.2 | Không có tài khoản mặc định | ✅ | Không đặt `ADMIN_EMAIL` thì không tạo admin, [BootstrapAdminTests](../src/test/java/com/authserver/user/BootstrapAdminTests.java). `.env.example` có giá trị mẫu, phải đổi trước khi dùng |
| 6.4.1 | Mã kích hoạt ngẫu nhiên, hết hạn nhanh hoặc dùng một lần | ✅ | 256 bit, dùng một lần, 24 giờ (xác minh) và 30 phút (đặt lại): [EmailVerificationTests](../src/test/java/com/authserver/auth/EmailVerificationTests.java), [PasswordTests](../src/test/java/com/authserver/password/PasswordTests.java) |
| 6.4.2 | Không có gợi ý mật khẩu hay câu hỏi bí mật | ✅ | Không có trong [openapi.yaml](api/openapi.yaml) |

## V7 Session Management

| Mục | Yêu cầu | | Bằng chứng |
|---|---|---|---|
| 7.2.1 | Token phiên được kiểm ở server | ✅ | [TokenService](../src/main/java/com/authserver/token/TokenService.java) `refresh` |
| 7.2.2 | Token phiên sinh động, không phải khoá tĩnh | ✅ | Như trên |
| 7.2.3 | Token tham chiếu có ít nhất 128 bit ngẫu nhiên | ✅ | [SecureTokens](../src/main/java/com/authserver/common/security/SecureTokens.java): `SecureRandom`, 256 bit |
| 7.2.4 | Đăng nhập thì sinh token mới và huỷ phiên hiện tại | 🟡 | Luôn sinh phiên mới. Phiên cũ của cùng trình duyệt không tự huỷ; người dùng thu hồi được trong danh sách phiên |
| 7.4.1 | Đăng xuất hay hết hạn thì phiên không dùng được nữa | 🟡 | Refresh token bị huỷ ngay, [LogoutTests](../src/test/java/com/authserver/token/LogoutTests.java). Access token còn dùng được tối đa 15 phút (NFR-07, [ADR 0003](adr/0003-access-token-jwt-rs256.md)) |
| 7.4.2 | Khoá tài khoản thì huỷ mọi phiên | ✅ | [AdminTests](../src/test/java/com/authserver/admin/AdminTests.java) `lockEndsSessionsAndBlocksLogin`; access token như 7.4.1 |

## V9 Self-contained Tokens

| Mục | Yêu cầu | | Bằng chứng |
|---|---|---|---|
| 9.1.1 | Kiểm chữ ký trước khi tin nội dung token | ✅ | [AccessTokenTests](../src/test/java/com/authserver/token/AccessTokenTests.java) |
| 9.1.2 | Chỉ nhận thuật toán trong danh sách cho phép, không có `none` | ✅ | Chỉ RS256, [JwtConfig](../src/main/java/com/authserver/common/config/JwtConfig.java); test `alg=none`, `HS256` trong AccessTokenTests |
| 9.1.3 | Khoá kiểm chữ ký lấy từ nguồn cấu hình sẵn | ✅ | [JwtKeys](../src/main/java/com/authserver/common/config/JwtKeys.java) chỉ đọc khoá từ cấu hình, không theo `jku`, `x5u`, `jwk` trong token |
| 9.2.1 | Kiểm thời hạn của token | ✅ | [AccessTokenTests](../src/test/java/com/authserver/token/AccessTokenTests.java) |

## Việc nên làm tiếp

1. **6.2.4:** thêm danh sách mật khẩu phổ biến vào `@ValidPassword`. Cần thêm yêu cầu mới và được duyệt.
2. **7.2.4:** khi đăng nhập mà request có cookie refresh còn sống thì thu hồi phiên đó.
