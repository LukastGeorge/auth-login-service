# 0001. Tự xây dịch vụ xác thực trên Spring Security (build, không buy)

- Trạng thái: **Đã chấp nhận** (Trường chọn "cách A", 2026-12-11)
- Ngày: 2026-12-13

## Bối cảnh

Cần một dịch vụ đăng ký, đăng nhập, cấp token và quản trị người dùng. Mục tiêu chính của dự án là portfolio:
Trường phải hiểu và giải thích được từng phần khi phỏng vấn Java Backend / DevSecOps.

## Các phương án đã cân nhắc

| Phương án | Ưu | Nhược |
|---|---|---|
| **A. Tự xây trên Spring Security** (resource server + logic đăng nhập tự viết) | Mọi luồng quan trọng là code của mình → giải thích được; học sâu Spring Security | Viết nhiều hơn; tự chịu trách nhiệm về lỗi bảo mật |
| B. Spring Authorization Server (máy chủ OAuth2/OIDC chuẩn) | Chuẩn công nghiệp, nghe chuyên nghiệp | Logic nằm trong thư viện, cấu hình nặng; khó giải thích sâu; quá lớn cho MVP |
| C. Mua/dùng sẵn: Keycloak, Auth0 | Nhanh, đã được kiểm chứng | Gần như không có code → giá trị CV thấp; không đạt mục tiêu học |

## Quyết định

Chọn **A**. Dùng các khối có sẵn của Spring Security (filter chain, `PasswordEncoder`, `JwtEncoder/JwtDecoder`)
thay vì tự viết mật mã; phần tự viết là luồng nghiệp vụ (đăng nhập, xoay vòng token, khoá tài khoản…).

## Hệ quả

- Tốt: hiểu và kiểm soát toàn bộ luồng; có nhiều chuyện để kể khi phỏng vấn.
- Xấu: khối lượng code và test lớn hơn B/C.
- Rủi ro: tự viết luồng bảo mật dễ sai → giảm bằng threat model (bước 3), test cho từng AC, SAST trong CI,
  và **không tự cài đặt thuật toán mật mã** (chỉ dùng thư viện chuẩn).
