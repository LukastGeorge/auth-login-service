# Tiến độ

## Đang ở bước: 4 — Sprint 0, xong phần 1–2 (chờ Trường review nhánh tài liệu và quyết định về JDK)

## Phiên gần nhất (2026-12-13)
- Đã làm:
  - Sprint 0 phần 1: `git init`, commit rỗng trên `main`, nhánh `docs/0-tai-lieu-du-an` với 6 commit tài liệu.
  - Sprint 0 phần 2: cài Temurin JDK 25.0.5 bằng winget.
  - Bước 1: Trường duyệt `02-requirements.md`; Q1–Q3 chọn phương án (a).
  - Kiểm tra vòng đời phiên bản: Spring Boot 3.x đã hết hỗ trợ OSS (30/06/2026); 4.2 ra 19/11/2026, hỗ trợ tới 31/12/2027.
  - Bước 2: viết và được duyệt toàn bộ `03-design.md` (4 phần), ADR 0001–0006 (+ bổ sung `sid` ở ADR 0003),
    `docs/api/openapi.yaml`. 11 sơ đồ Mermaid và tệp OpenAPI đã kiểm vẽ/đọc được.
  - Sửa bản mẫu quy trình (dòng "Spring Boot 3.x") và project-info theo ADR 0002.
  - Bước 3: viết `docs/threat-model.md` — 6 tài sản, sơ đồ ranh giới tin cậy, các mối đe dọa STRIDE theo 6 nhóm luồng,
    2 câu hỏi (TQ1, TQ2), 4 bổ sung thiết kế → **Trường đã duyệt**, TQ1 và TQ2 chọn (b).
  - Ghi ngược threat model vào `02-requirements.md` (BR-09, AC-01.5, AC-01.6, AC-03.4, AC-04.4, AC-11.1, AC-18.2, NFR-19),
    `03-design.md` (cột `sessions.expires_at`, khoá Redis thư cảnh báo, quy ước link email, sơ đồ 4.1–4.3), ADR 0004 (bổ sung hạn
    tuyệt đối 30 ngày), `openapi.yaml` (mô tả 423, refresh, register). Đã kiểm lại: 11 sơ đồ Mermaid vẽ được, OpenAPI 0 lỗi.
- Quyết định:
  - Java 25 + Spring Boot 4.2 + Maven; JWT RS256 + JWKS + claim `sid`; refresh token băm SHA-256, xoay vòng, cookie HttpOnly;
    PostgreSQL + Flyway + Redis; modular monolith; tách bảng `sessions`; lỗi theo RFC 9457.
  - Threat model: bị khoá mà sai mật khẩu → 401 (chỉ đúng mật khẩu mới 423); phiên có hạn tuyệt đối 30 ngày.
  - Sprint 0: Trường duyệt kế hoạch 4 phần; xoá `docs/_nhap/` và `docs/diagrams/`.
- Tồn đọng:
  - Chưa có remote GitHub → chưa push, chưa tạo được Issues. Trường tự tạo repo công khai.
  - Nhánh `docs/0-tai-lieu-du-an` chờ Trường review và merge vào `main`.
  - Máy có 2 bản JDK 25: Temurin 25.0.5 (mới cài, đứng đầu PATH) và Microsoft 25.0.3 (có sẵn, JAVA_HOME người dùng, Maven dùng) → chờ Trường chọn giữ bản nào.
  - Git cảnh báo đổi LF → CRLF: nên thêm `.gitattributes` (LF cho mọi tệp văn bản) ở phần 3.
  - Đề xuất chưa chốt: 2FA và Google đi lại bước 1–3 riêng khi bắt đầu v1.0.
  - Checklist ASVS 5.0 (`docs/asvs-checklist.md`) làm ở Sprint 0.

## Việc tiếp theo
1. Trường review nhánh `docs/0-tai-lieu-du-an` và chọn bản JDK 25.
2. Sprint 0 phần 3: khung Spring Boot, Docker Compose, `.env.example`, `.gitattributes` (duyệt danh sách dependency trước).
3. Sprint 0 phần 4: CI bảo mật (chọn công cụ).
