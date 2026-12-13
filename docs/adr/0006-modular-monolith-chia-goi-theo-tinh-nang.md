# 0006. Kiến trúc ứng dụng: modular monolith, chia gói theo tính năng

- Trạng thái: **Đã chấp nhận** (Trường, 2026-12-13)
- Ngày: 2026-12-13

## Bối cảnh

Hệ thống có khoảng 6 nhóm chức năng (xác thực, token, mật khẩu, quản trị, nhật ký, giới hạn tần suất), một người làm,
chạy bằng `docker compose`. Quy tắc dự án yêu cầu chia lớp rõ ràng controller → service → repository, DTO tách khỏi entity.

## Các phương án đã cân nhắc

| Phương án | Ưu | Nhược |
|---|---|---|
| A. Microservices (tách auth, user, audit…) | Nghe "hiện đại" | Phức tạp vận hành, giao tiếp mạng, transaction phân tán — không có lợi gì ở quy mô này |
| B. Monolith chia gói theo lớp (`controller/`, `service/`, `repository/`) | Quen thuộc | Code của một tính năng nằm rải rác ở nhiều thư mục; khó thấy ranh giới |
| **C. Modular monolith: gói theo tính năng, trong mỗi gói chia lớp** | Một tính năng nằm gọn một chỗ; ranh giới rõ, sau này tách được | Phải giữ kỷ luật để các gói không gọi chéo lung tung |

## Quyết định

**C.** Một ứng dụng Spring Boot; gói gốc `com.authserver`, mỗi tính năng một gói con (`auth`, `token`, `password`,
`user`, `admin`, `audit`, `ratelimit`, `mail`, `common`). Trong mỗi gói: `*Controller` → `*Service` → `*Repository`,
DTO là `record`, entity không bao giờ trả thẳng ra API. Các gói chỉ gọi nhau qua service công khai, không dùng repository của gói khác.

## Hệ quả

- Tốt: dễ đọc, dễ review theo tính năng; khớp với cách chia issue (mỗi issue ≈ một gói).
- Xấu: không tự động chặn được việc gọi chéo sai → có thể thêm test kiến trúc (ArchUnit) sau, cần một ADR riêng khi thêm dependency.
- Rủi ro: thấp.
