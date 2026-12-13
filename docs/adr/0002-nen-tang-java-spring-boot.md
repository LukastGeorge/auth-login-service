# 0002. Nền tảng: phiên bản Java, Spring Boot và công cụ build

- Trạng thái: **Đã chấp nhận** (Trường, 2026-12-13)
- Ngày: 2026-12-13

## Bối cảnh

- Bản mẫu quy trình ghi "Spring Boot 3.x", và bản nháp ghi Java 21. Kiểm tra ngày 2026-12-13:
  - **Spring Boot 3.5 (bản 3.x cuối) đã hết hỗ trợ mã nguồn mở từ 30/06/2026**: không còn bản vá bảo mật miễn phí.
  - Spring Boot 4.0 (11/2025) hết hỗ trợ 31/12/2026 · 4.1 (06/2026) hết 31/07/2027 · **4.2 (19/11/2026) hết 31/12/2027**.
- Một dự án DevSecOps mà khởi đầu trên phiên bản đã hết hỗ trợ thì công cụ quét dependency sẽ báo lỗ hổng không có bản vá,
  và nhà tuyển dụng sẽ hỏi vì sao.
- Java LTS hiện có: 21 (09/2023) và 25 (09/2025). Spring Boot 4 chạy trên Java 17 trở lên.
- Máy dev mới có JRE 8 → phải cài JDK mới, nên chọn phiên bản nào cũng tốn công như nhau.

## Các phương án đã cân nhắc

| Phương án | Ưu | Nhược |
|---|---|---|
| A. Java 21 + Spring Boot 3.5 | Tài liệu, ví dụ trên mạng nhiều nhất | **Đã hết hỗ trợ** → loại |
| B. Java 21 + Spring Boot 4.2 | Java 21 phổ biến trong tin tuyển dụng; Spring Boot còn hỗ trợ tới cuối 2027 | Không phải LTS mới nhất |
| **C. Java 25 + Spring Boot 4.2** | LTS mới nhất, hỗ trợ dài nhất; đúng quy tắc "Java LTS mới nhất" của bản mẫu | Một số công cụ có thể chậm hỗ trợ Java 25 → phải kiểm ở Sprint 0 |

Công cụ build: **Maven** (kèm Maven Wrapper) — đã cài sẵn, phổ biến nhất trong doanh nghiệp Java ở Việt Nam;
Gradle nhanh hơn nhưng thêm một thứ phải học mà không tăng giá trị cho mục tiêu dự án.

## Quyết định

**C. Java 25 + Spring Boot 4.2.x + Maven.** Nếu ở Sprint 0 phát hiện công cụ nào (JaCoCo, Testcontainers, Trivy…)
chưa chạy được với Java 25 thì lùi về **B** và cập nhật ADR này.

## Hệ quả

- Tốt: còn hỗ trợ bảo mật suốt thời gian làm và dùng dự án; dùng được tính năng Java mới (record, pattern matching, virtual thread).
- Xấu: Spring Boot 4 / Spring Security 7 đổi một số API so với 3.x → nhiều hướng dẫn trên mạng đã cũ, phải đọc tài liệu chính thức.
- Rủi ro: tương thích công cụ với Java 25 → kiểm ở Sprint 0, có phương án lùi B.
- Việc kéo theo: sửa dòng "Spring Boot 3.x" trong bản mẫu quy trình thành "Spring Boot bản còn hỗ trợ mới nhất".
