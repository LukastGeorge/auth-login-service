# One-pager — Auth Login Server

- Bước: 0 (One-pager) · Trạng thái: **Đã duyệt** (Trường, 2026-12-11)
- Ngày: 2026-12-11

## Vấn đề

Gần như ứng dụng nào cũng cần đăng nhập. Nhưng làm cho an toàn thì khó: lưu mật khẩu đúng cách, chống dò mật khẩu,
token bị đánh cắp, quên mật khẩu, khoá tài khoản, phân quyền. Một dịch vụ xác thực riêng xử lý tất cả những việc đó
một lần, để các ứng dụng khác chỉ cần kiểm token.

Với Trường, đây cũng là cách chứng minh năng lực **Java Backend** và **DevSecOps** trên CV: nhà tuyển dụng hỏi
về xác thực rất thường xuyên, và một dự án làm đúng quy trình doanh nghiệp (tài liệu → thiết kế → threat model → CI
bảo mật → code) nổi bật hơn hẳn một CRUD.

## Người dùng

| Ai | Cần gì |
|---|---|
| Người dùng cuối của một app web/mobile | Đăng ký, đăng nhập an toàn, khôi phục khi quên mật khẩu, bật 2FA |
| Quản trị viên | Xem, khoá/mở khoá người dùng, đổi vai trò, xem nhật ký bảo mật |
| Dịch vụ khác (backend) | Tự kiểm access token qua khoá công khai (JWKS), không phải gọi lại auth server |
| **Nhà tuyển dụng** (người đọc thực sự của repo) | Hiểu dự án trong 2 phút, chạy thử bằng một lệnh, thấy test và CI xanh |

## Phạm vi MVP

Chia làm hai mốc để có bản dùng được sớm:

**v0.1 — MVP**
- Đăng ký, đăng nhập email/mật khẩu (bcrypt).
- Access token JWT ngắn hạn (ký RS256, có JWKS) + refresh token xoay vòng, phát hiện dùng lại.
- Đăng xuất, đăng xuất mọi thiết bị, xem/thu hồi phiên đăng nhập.
- Xác minh email, quên/đặt lại/đổi mật khẩu.
- Chống dò mật khẩu: giới hạn tần suất + khoá tài khoản tạm thời.
- Phân quyền USER/ADMIN, API quản trị, nhật ký bảo mật.
- Swagger, `docker compose up`, test tích hợp, CI có quét bảo mật.

**v1.0 — Bản đầy đủ**
- Xác thực 2 lớp (TOTP + mã khôi phục).
- Đăng nhập bằng Google.
- Trang demo HTML tĩnh để thử Google login và quét QR 2FA.

## Non-goals (không làm)

- Frontend đầy đủ; Swagger và một trang demo tĩnh là đủ.
- Làm máy chủ OAuth2/OIDC cho ứng dụng bên thứ ba (Spring Authorization Server) hay dùng Keycloak/Auth0.
- Đổi email, xoá tài khoản, xuất dữ liệu cá nhân.
- 2FA qua SMS/email, passkey/WebAuthn, đăng nhập bằng nhà cung cấp khác ngoài Google.
- Đa ngôn ngữ, đa tenant.
- Triển khai bản demo lên internet (quyết định sau v1.0).

## Thất bại dù chạy được

- Có code mà Trường không giải thích được khi phỏng vấn.
- Lưu mật khẩu hoặc token dạng thô; có secret trong repo.
- Lộ việc một email có tồn tại hay không.
- CI chỉ "xanh" nhờ tắt bước test hoặc quét bảo mật.

## Tiêu chí thành công

1. Clone repo về → chạy bằng `docker compose up` → mở Swagger thử được toàn bộ luồng, trong vòng 5 phút.
2. Mọi acceptance criteria của MVP có test tự động; test tích hợp chạy với PostgreSQL/Redis thật (Testcontainers);
   độ phủ tầng service ≥ 80%.
3. CI xanh với đủ: build, test, lint, SAST (Semgrep/CodeQL), quét dependency, Trivy, gitleaks.
4. Có threat model STRIDE cho các luồng đăng nhập, refresh, quên mật khẩu, 2FA, Google; mỗi mối đe dọa có biện pháp và test tương ứng.
5. README có sơ đồ Mermaid các luồng chính, danh sách quyết định bảo mật kèm lý do, và ADR cho từng lựa chọn công nghệ.
6. Trường trả lời được các câu hỏi trong mục "Điểm phỏng vấn" của từng bước.

## Rủi ro chính

| Rủi ro | Cách giảm |
|---|---|
| Phạm vi lớn, dễ bỏ dở giữa chừng | Chia v0.1 / v1.0; mỗi issue nhỏ, có PR riêng |
| Spring Security khó, dễ chép cấu hình mà không hiểu | Mỗi phần bảo mật có ADR + "Điểm phỏng vấn" giải thích |
| Máy dev mới có JRE 8 | Cài JDK 21 ở Sprint 0 |
| Google OAuth cần tài khoản Google Cloud | Để ở v1.0; tính năng tự tắt khi chưa có khoá |

## Đã chốt khi duyệt

- Chia hai mốc v0.1 (MVP) và v1.0 như trên.
- Hạn chót: chưa đặt.
- *Đề xuất của AI (chưa được Trường chốt riêng):* theo `CLAUDE.md`, mỗi tính năng lớn đi qua đủ các bước.
  Vì vậy bước 1–3 hiện tại chỉ làm cho v0.1; 2FA và Google sẽ đi lại bước 1–3 khi bắt đầu v1.0.
