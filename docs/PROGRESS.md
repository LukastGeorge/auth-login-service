# Tiến độ

## Đang ở bước: 4 — Sprint 0, xong phần 1–3 (chờ Trường review nhánh `chore/0-khung-du-an`)

## Phiên gần nhất (2026-12-13)
- Đã làm:
  - Bước 1: Trường duyệt `02-requirements.md`; Q1–Q3 chọn phương án (a).
  - Kiểm tra vòng đời phiên bản: Spring Boot 3.x đã hết hỗ trợ OSS (30/06/2026); 4.2 ra 19/11/2026, hỗ trợ tới 31/12/2027.
  - Bước 2: viết và được duyệt toàn bộ `03-design.md` (4 phần), ADR 0001–0006 (+ bổ sung `sid` ở ADR 0003),
    `docs/api/openapi.yaml`. 11 sơ đồ Mermaid và tệp OpenAPI đã kiểm vẽ/đọc được.
  - Bước 3: `docs/threat-model.md` → **Trường đã duyệt**, TQ1 và TQ2 chọn (b); đã ghi ngược vào yêu cầu, thiết kế, OpenAPI, ADR 0004.
  - Sprint 0 phần 1: `git init`, commit rỗng trên `main`; nhánh `docs/0-tai-lieu-du-an` (7 commit) → Trường duyệt, **đã merge vào `main`** (`694f9ac`).
  - Sprint 0 phần 2: cài Temurin JDK 25.0.5 (winget); đổi JAVA_HOME cấp người dùng sang bản này (trước đó trỏ Microsoft JDK 25.0.3).
  - Sprint 0 phần 3 (nhánh `chore/0-khung-du-an`, 8 commit): `.gitattributes`, `.gitignore`, `pom.xml` (Spring Boot 4.2.0, Java 25,
    springdoc 3.3.0, Testcontainers 2.0.5), Maven Wrapper 3.3.4 → Maven 3.9.16 có ghim SHA-256, khung ứng dụng + `SecurityConfig`
    đóng mặc định, `application.yml`, 3 test tích hợp, `Dockerfile` nhiều tầng (user 10001), `docker-compose.yml` (postgres 18.7,
    redis 8.12.2, mailpit 1.35.1, chỉ đọc, `cap_drop: ALL`), `.env.example`, `.dockerignore`.
  - Kiểm tra: `./mvnw verify` → 3/3 test qua (cần cờ, xem Tồn đọng); `docker compose up --build` → 4 dịch vụ healthy,
    health 200 `UP`, Swagger 200, đường dẫn lạ 403, `/actuator/env` 403, container chạy uid 10001, `/app` chỉ đọc, log JSON.
    Đã `docker compose down -v`.
- Quyết định:
  - Java 25 + Spring Boot 4.2 + Maven; JWT RS256 + JWKS + claim `sid`; refresh token băm SHA-256, xoay vòng, cookie HttpOnly;
    PostgreSQL + Flyway + Redis; modular monolith; tách bảng `sessions`; lỗi theo RFC 9457.
  - Threat model: bị khoá mà sai mật khẩu → 401 (chỉ đúng mật khẩu mới 423); phiên có hạn tuyệt đối 30 ngày.
  - Sprint 0: xoá `docs/_nhap/`, `docs/diagrams/`; dependency theo danh sách đã duyệt; không Lombok/MapStruct.
- Tồn đọng:
  - **Lỗi môi trường trên máy dev (Windows):** Java không mở được Unix domain socket trong thư mục tạm của user
    (`Unable to establish loopback connection`), nên `HttpClient`/`Selector` lỗi. Ứng dụng trong Docker (Linux) không bị.
    Tạm thời chạy test bằng: `./mvnw verify "-DargLine=-Djdk.net.unixdomain.tmpdir=E:\Workspace\auth-login-server\target"`.
    Chờ Trường chọn cách sửa lâu dài.
  - Chưa có remote GitHub → chưa push, chưa tạo được Issues. Trường tự tạo repo công khai.
  - Đề xuất chưa chốt: 2FA và Google đi lại bước 1–3 riêng khi bắt đầu v1.0.
  - Checklist ASVS 5.0 (`docs/asvs-checklist.md`), README, SECURITY.md, CHANGELOG, PR template: làm ở phần 4 hoặc trước release.

## Việc tiếp theo
1. Trường review nhánh `chore/0-khung-du-an`, chọn cách sửa lỗi socket trên Windows, rồi merge.
2. Sprint 0 phần 4: CI bảo mật (build, test, lint, SAST, quét dependency, Trivy, gitleaks, pre-commit) — chọn công cụ trước.
3. Trường tạo repo GitHub để CI chạy được.
