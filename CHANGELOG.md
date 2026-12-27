# Changelog

Theo [Keep a Changelog](https://keepachangelog.com/) và [Semantic Versioning](https://semver.org/).

## [Chưa phát hành]

Mốc v0.1.0.

### Thêm
- Đăng ký, xác minh email, gửi lại link xác minh (US-01, US-02).
- Đăng nhập bằng email và mật khẩu; access token JWT RS256, khoá công khai ở JWKS (US-03, US-18).
- Refresh token xoay vòng, phát hiện dùng lại (US-04, US-05).
- Đăng xuất một hoặc mọi thiết bị, xem và thu hồi phiên (US-06, US-07).
- Thông tin tài khoản (US-08); quên, đặt lại, đổi mật khẩu (US-09, US-10).
- Khoá tạm sau 5 lần sai mật khẩu, giới hạn tần suất theo IP và email (US-11, US-12).
- Admin đầu tiên, danh sách, khoá/mở khoá, đổi vai trò (US-13 → US-16).
- Nhật ký bảo mật có lọc và phân trang (US-17).
- Chạy bằng Docker Compose, Swagger (US-19); CI có CodeQL, gitleaks, Trivy (US-20).
