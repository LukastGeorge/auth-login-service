# Tiến độ

## Đang ở bước: 5 — Phát triển (Sprint 0 đã duyệt 2026-12-13; chưa bắt đầu issue nào)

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
  - Kiểm tra: `./mvnw verify` → 3/3 test qua; `docker compose up --build` → 4 dịch vụ healthy,
    health 200 `UP`, Swagger 200, đường dẫn lạ 403, `/actuator/env` 403, container chạy uid 10001, `/app` chỉ đọc, log JSON.
    Đã `docker compose down -v`.
  - Nhánh `chore/0-khung-du-an` (10 commit) → Trường duyệt, **đã merge vào `main`** (`71b67e4`).
  - Sprint 0 phần 4 (nhánh `ci/0-pipeline-bao-mat`, 7 commit): Spotless + google-java-format, JaCoCo (≥ 80% lớp `*Service`),
    Mockito nạp làm Java agent; `.github/workflows/ci.yml` (build/test/độ phủ, gitleaks, Trivy fs, Trivy image),
    `codeql.yml` (SAST, security-extended), `dependabot.yml`, mẫu PR, `.pre-commit-config.yaml` (gitleaks, chưa cài).
    Action của GitHub ghim theo commit SHA; Trivy/gitleaks chạy bằng image ghim digest; token CI chỉ đọc.
  - Kiểm tra trên máy: `./mvnw verify` qua (3/3 test, Spotless sạch, JaCoCo đạt, hết cảnh báo Mockito); actionlint 0 lỗi;
    gitleaks quét 17 commit, không có secret; Trivy fs 0 lỗ hổng HIGH/CRITICAL có bản vá; Trivy image lần đầu **chặn** vì
    busybox/openssl của image nền → thêm `apk upgrade` trong Dockerfile → quét lại 0 lỗ hổng.
  - Trường duyệt phần 4. Cài `pre-commit` 4.7.0 (`pip install --user`, chạy bằng `python -m pre_commit` vì thư mục Scripts
    chưa nằm trong PATH) + `pre-commit install`; chạy thử: toàn repo Passed, commit chứa token giả bị chặn.
  - Nhánh `ci/0-pipeline-bao-mat` merge vào `main`.
  - Trường tạo repo công khai https://github.com/LukastGeorge/auth-login-service (tên repo khác tên thư mục `auth-login-server`).
    Theo Trường đồng ý: thêm remote `origin`, push `main` (29 commit, đều đứng tên LukastGeorge, email noreply).
  - CI lần đầu trên GitHub **xanh toàn bộ**: build/test/độ phủ, gitleaks, Trivy fs, Trivy image, CodeQL (0 cảnh báo).
    → **Trường duyệt Sprint 0.**
  - Kiểm tra theo câu hỏi của Trường: `.env` không có trên GitHub (404); `.env.example` chỉ có giá trị giữ chỗ.
  - Dependabot tự mở 2 PR: #1 nâng image Temurin 25 → 27 (không phải LTS, trái ADR 0002); #2 nâng Maven 3.9.16 → 3.10.3
    (CI đỏ: runner không tải được Maven, nghi Maven Central chặn tạm thời). Nhánh `chore/0-dependabot-chan-nang-ban-lon`:
    Dependabot bỏ qua bản lớn của image Docker.
- Quyết định:
  - Lỗi Java không mở được Unix domain socket trong thư mục tạm của user trên máy dev: Trường chọn sửa ở cấp máy bằng biến
    `JDK_JAVA_OPTIONS=-Djdk.net.unixdomain.tmpdir=C:\Temp` (cấp người dùng), không sửa `pom.xml`. Đã kiểm: test qua không cần cờ.
  - Java 25 + Spring Boot 4.2 + Maven; JWT RS256 + JWKS + claim `sid`; refresh token băm SHA-256, xoay vòng, cookie HttpOnly;
    PostgreSQL + Flyway + Redis; modular monolith; tách bảng `sessions`; lỗi theo RFC 9457.
  - Threat model: bị khoá mà sai mật khẩu → 401 (chỉ đúng mật khẩu mới 423); phiên có hạn tuyệt đối 30 ngày.
  - Sprint 0: xoá `docs/_nhap/`, `docs/diagrams/`; dependency theo danh sách đã duyệt; không Lombok/MapStruct.
- Tồn đọng:
  - PR Dependabot #1 (Java 27) cần đóng; PR #2 (Maven 3.10.3) cần chạy lại CI rồi review — chờ Trường quyết.
  - Image Trivy/gitleaks trong `ci.yml` không được Dependabot cập nhật → phải cập nhật tay định kỳ.
  - Đề xuất chưa chốt: 2FA và Google đi lại bước 1–3 riêng khi bắt đầu v1.0.
  - Checklist ASVS 5.0 (`docs/asvs-checklist.md`), README, SECURITY.md, CHANGELOG: làm trước release (README có thể làm sớm khi có repo).

## Việc tiếp theo
1. Push nhánh `chore/0-dependabot-chan-nang-ban-lon`, mở PR (PR đầu tiên do người mở), CI xanh → merge.
2. Xử lý 2 PR Dependabot.
3. Tạo 12 Issue theo `02-requirements.md` mục 6 (Trường xem danh sách trước), rồi làm Issue Đăng ký.
