# Tiến độ

## Đang ở bước: 5 — Phát triển (v0.1: 9/10 issue đã có code, còn #16)

## Phiên gần nhất (2026-12-25) — TẠM DỪNG theo Trường, mai làm tiếp
- Trường chốt cho lượt này: làm hết 10 issue v0.1, **mỗi issue một nhánh xếp chồng** (nhánh sau tách từ nhánh trước);
  được push nhánh và mở PR, **không merge** các PR đó (Trường review và merge).
- Đã làm trên GitHub: merge PR #3; Dependabot tự đóng PR #1, #4; tạo issue #7–#18 (#17, #18 thuộc Sprint 0, đã đóng).
  Số issue trong `02-requirements.md` mục 6 cộng 6 ra số trên GitHub (#1 → #7 … #10 → #16).

| Nhánh | Issue | PR | `./mvnw verify` ở máy |
|---|---|---|---|
| `feat/7-dang-ky` | #7 US-01 | #20 | qua, 27 test |
| `feat/8-xac-minh-email` | #8 US-02 | #21 | qua, 35 test |
| `feat/9-dang-nhap-jwt` | #9 US-03, US-18 | #22 | qua, 59 test |
| `feat/10-refresh-xoay-vong` | #10 US-04, US-05 | #23 | qua, 67 test |
| `feat/11-dang-xuat-thong-tin` | #11 US-06, US-08 | #24 | qua, 73 test |
| `feat/12-quan-ly-phien` | #12 US-07, NFR-18 | #25 | qua, 79 test |
| `feat/13-mat-khau` | #13 US-09, US-10 | #26 | qua, 89 test |
| `feat/14-khoa-tam-gioi-han-tan-suat` | #14 US-11, US-12 | chưa push | **chưa xong** (dừng giữa chừng) |
| `feat/15-quan-tri` | #15 US-13–US-16 | chưa push | **chưa chạy**, mới compile được |
| `feat/16-nhat-ky-bao-mat` | #16 US-17 | chưa push | chưa có code, chỉ có ghi chú này |

- CI trên GitHub (lúc dừng):
  - **Trivy đỏ ở các PR** vì CVE-2026-118028 (CRITICAL, tomcat-embed-core 11.0.27, bản vá 11.0.29), không do code của các nhánh.
    PR Dependabot **#19** (Spring Boot 4.2.1) xanh toàn bộ. **Chờ Trường quyết định merge #19.**
  - PR #24: job build đỏ vì Maven không tải được `surefire-junit-platform` trên runner, test chưa chạy → chạy lại job.
  - PR #25, #26: CodeQL và Trivy image chưa có kết quả.
- Lệch thiết kế, đã sửa `03-design.md`: `one_time_tokens` thành V2, `sessions` thành V3 (mục 2.6); đếm lần sai mật khẩu
  dưới khoá dòng (mục 2.2, 4.2). `openapi.yaml`: `page` tối đa 1.000.000.
- Lưu ý khi review: CSRF được bỏ qua cho riêng `/api/**` (lý do ghi trong `SecurityConfig`), không tắt toàn bộ.
- Tồn đọng: PR Dependabot #5 (GitHub Actions) chưa review. `.env` ở máy chưa có `ADMIN_EMAIL`, `ADMIN_PASSWORD` (xem `.env.example`).

## Việc tiếp theo
1. Bật Docker Desktop, chạy trọn `./mvnw verify` cho #14 rồi #15; sửa nếu lỗi (rebase các nhánh phía trên); push, mở PR
   (base là nhánh ngay trước).
2. Viết #16 (US-17), theo `03-design.md`:
   - `V4__create_audit_logs.sql` (id identity, `user_id` có thể NULL, `event_type`, `ip`, `user_agent`, `details` JSONB, `created_at`).
   - Package `audit`; `AuditService` ghi trong cùng transaction với thay đổi; `GET /api/v1/admin/audit-logs` có lọc và phân trang.
   - Chỗ gọi: `AuthService.register`, `EmailVerificationService.verify`, `LoginService.login`, `TokenService.refresh` (token bị dùng lại),
     `PasswordService.reset/change`, `AdminService.lock/unlock/changeRole`. Phần lớn chưa nhận `ClientInfo`, phải truyền xuống.
   - Không ghi mật khẩu hay token vào `details`; email không tồn tại thì chỉ ghi dạng đã che.
3. Nhánh tài liệu: README, SECURITY.md, CHANGELOG, checklist ASVS, runbook (đổi khoá JWT), test so `openapi.yaml` với `/v3/api-docs`.
4. Chạy thật bằng `docker compose up --build` (cả khi tắt Redis), đo NFR-08/09; merge thử #19 ở máy rồi chạy `verify`.

## Phiên trước (2026-12-13)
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
  - Image Trivy/gitleaks trong `ci.yml` không được Dependabot cập nhật → phải cập nhật tay định kỳ.
  - Đề xuất chưa chốt: 2FA và Google đi lại bước 1–3 riêng khi bắt đầu v1.0.
  - Checklist ASVS 5.0 (`docs/asvs-checklist.md`), README, SECURITY.md, CHANGELOG: làm trước release (README có thể làm sớm khi có repo).
