# Auth Login Service

[![CI](https://github.com/LukastGeorge/auth-login-service/actions/workflows/ci.yml/badge.svg)](https://github.com/LukastGeorge/auth-login-service/actions/workflows/ci.yml)
[![CodeQL](https://github.com/LukastGeorge/auth-login-service/actions/workflows/codeql.yml/badge.svg)](https://github.com/LukastGeorge/auth-login-service/actions/workflows/codeql.yml)

Dịch vụ backend lo đăng ký, đăng nhập và phân quyền cho các ứng dụng khác, qua REST API. Tự xây trên Spring Security
thay vì dùng Keycloak hay Auth0, để hiểu và giải thích được từng quyết định bảo mật.

**Công nghệ:** Java 25 · Spring Boot 4.2 · Spring Security 7 · PostgreSQL 18 · Redis 8 · Flyway · Docker · GitHub Actions

## Làm được gì

- **Tài khoản:** đăng ký, xác minh email, quên / đặt lại / đổi mật khẩu.
- **Phiên đăng nhập:** access token JWT 15 phút, refresh token xoay vòng, đăng xuất một hoặc mọi thiết bị, xem và thu hồi phiên.
- **Chống tấn công:** khoá tạm sau 5 lần sai, giới hạn tần suất, phát hiện refresh token bị đánh cắp.
- **Quản trị:** danh sách người dùng, khoá / mở khoá, đổi vai trò, nhật ký bảo mật.
- **Dịch vụ khác** tự kiểm access token bằng khoá công khai (JWKS), không phải gọi lại.

## Chạy thử

Cần Docker và Git.

```bash
git clone https://github.com/LukastGeorge/auth-login-service.git && cd auth-login-service
cp .env.example .env          # rồi đổi các giá trị change-me
docker compose up --build
```

Mở [Swagger](http://localhost:8080/swagger-ui.html) và [Mailpit](http://localhost:8025) (hộp thư giả, bắt mọi email gửi ra):

1. `POST /auth/register`, rồi mở Mailpit, chép phần sau `#token=` trong link.
2. `POST /auth/verify-email` với mã đó, rồi `POST /auth/login`.
3. Bấm **Authorize**, dán `accessToken`, thử các API `me`. Đăng nhập bằng `ADMIN_EMAIL` để thử các API `admin`.

Cổng 5432 đã có chương trình khác dùng thì đặt `POSTGRES_HOST_PORT=5433` trong `.env`.

## Kiến trúc

Một ứng dụng duy nhất, chia gói theo tính năng; gói này chỉ gọi gói kia qua service
([ADR 0006](docs/adr/0006-modular-monolith-chia-goi-theo-tinh-nang.md)).

```mermaid
flowchart LR
    client(["Web / mobile"]) -->|HTTPS| app["Auth service<br/>(Spring Boot)"]
    other(["Dịch vụ khác"]) -->|lấy khoá công khai| app
    app --> pg[("PostgreSQL<br/>người dùng, phiên, nhật ký")]
    app --> redis[("Redis<br/>bộ đếm giới hạn tần suất")]
    app -->|bất đồng bộ| smtp["SMTP"]
```

### Đăng nhập và làm mới token

```mermaid
sequenceDiagram
    participant C as Client
    participant A as Auth service
    participant DB as PostgreSQL
    C->>A: POST /auth/login (email, mật khẩu)
    A->>A: so mật khẩu bằng bcrypt
    A->>DB: tạo phiên, lưu SHA-256 của refresh token R1
    A-->>C: access token (15 phút) + cookie R1 (HttpOnly)
    Note over C,A: access token hết hạn
    C->>A: POST /auth/refresh (cookie R1)
    A->>DB: đánh dấu R1 đã dùng, lưu R2
    A-->>C: access token mới + cookie R2
```

### Khi refresh token bị đánh cắp

```mermaid
sequenceDiagram
    participant K as Kẻ trộm (có R1)
    participant A as Auth service
    participant C as Chủ thật (đang giữ R2)
    K->>A: POST /auth/refresh (R1 đã dùng)
    A->>A: R1 dùng lần hai → thu hồi cả phiên, ghi nhật ký
    A-->>K: 401
    C->>A: POST /auth/refresh (R2)
    A-->>C: 401, đăng nhập lại
```

Các luồng còn lại nằm trong [thiết kế](docs/03-design.md).

## Quyết định bảo mật

| Quyết định | Vì sao |
|---|---|
| Access token JWT ký **RS256**, sống 15 phút ([ADR 0003](docs/adr/0003-access-token-jwt-rs256.md)) | Dịch vụ khác chỉ cần khoá công khai để kiểm, nên lộ một dịch vụ không làm lộ khoá ký |
| Refresh token trong cookie **HttpOnly, Secure, SameSite=Strict** ([ADR 0004](docs/adr/0004-refresh-token-xoay-vong-trong-cookie.md)) | JavaScript không đọc được nên XSS không lấy được; trang khác không gửi kèm được nên chống CSRF |
| Mỗi refresh token **chỉ dùng một lần** | Token bị trộm lộ ra ngay khi cả hai bên cùng dùng, và cả phiên bị thu hồi |
| Database chỉ lưu **bản băm** của token | Lộ database cũng không đăng nhập được |
| Đăng ký, quên mật khẩu luôn trả **202**; đăng nhập sai luôn trả cùng một lỗi | Không dò được email nào có tài khoản. Email không tồn tại vẫn tốn một lần bcrypt để thời gian trả lời gần như nhau |
| Bị khoá mà **sai** mật khẩu thì vẫn trả 401, chỉ **đúng** mật khẩu mới thấy 423 | Người ngoài không biết tài khoản nào đang bị khoá |
| Redis hỏng thì **bỏ qua** giới hạn tần suất | Lỗi của bộ đếm không được làm mọi người mất đăng nhập; khoá tạm nằm ở PostgreSQL nên vẫn chạy |
| Quyền admin được **kiểm lại trong database** trước khi sửa | Token của admin vừa bị hạ quyền vẫn ghi ADMIN thêm tối đa 15 phút |

Phân tích đầy đủ: [threat model (STRIDE)](docs/threat-model.md) · [đối chiếu OWASP ASVS 5.0](docs/asvs-checklist.md).

## Giới hạn đã biết

- **Access token đã phát vẫn dùng được tối đa 15 phút** sau khi đăng xuất hay bị khoá. Đổi lại, mỗi request không phải hỏi database.
- **Frontend phải cùng site với API** (ví dụ `app.example.com` và `api.example.com`), vì cookie là `SameSite=Strict`.
- **Hai tab cùng làm mới token một lúc** thì tab sau bị coi là dùng lại token, và phải đăng nhập lại. Frontend nên chỉ cho một tab làm mới.
- **Ai biết email cũng khoá tạm được tài khoản đó** 15 phút bằng cách cố tình nhập sai.
- **Chưa chặn mật khẩu phổ biến** như `12345678` (ASVS 6.2.4).
- **Nhật ký bảo mật chưa có thời hạn lưu**, bảng sẽ lớn dần.

## Khi đưa lên môi trường thật

| Biến | Đặt gì |
|---|---|
| `JWT_PRIVATE_KEY` | Khoá RSA cố định ([cách tạo và thay](docs/runbook.md)). Chạy ngoài Compose mà thiếu khoá thì ứng dụng không khởi động |
| `JWT_ALLOW_GENERATED_KEY` | `false`. File Compose để `true` cho tiện chạy thử |
| `JWT_ISSUER` | Địa chỉ công khai của dịch vụ |
| `FRONTEND_URL` | Gốc của link trong email; cũng là trang được phép gọi API (CORS) |
| `FORWARD_HEADERS_STRATEGY` | `native` khi đứng sau reverse proxy, để lấy đúng IP người dùng. Chỉ bật khi proxy tự ghi đè `X-Forwarded-For` |
| `MAIL_HOST`, `MAIL_USERNAME`, `MAIL_PASSWORD` | SMTP thật, kèm `MAIL_SMTP_AUTH=true` và `MAIL_SMTP_STARTTLS=true` |

`docker-compose.yml` là để chạy ở máy: `JWT_ISSUER`, `FORWARD_HEADERS_STRATEGY` và các biến SMTP phải được thêm vào phần
`environment` của `app`.

## Test và CI

```bash
./mvnw verify    # cần Docker: test chạy với PostgreSQL và Redis thật (Testcontainers)
```

- 134 test; mỗi tiêu chí nghiệm thu của API có ít nhất một test. Độ phủ dưới 80% ở tầng service thì build đỏ.
- Mỗi pull request được build, test, kiểm định dạng, quét bằng CodeQL, gitleaks và Trivy.
- `ApiContractTests` so [openapi.yaml](docs/api/openapi.yaml) với API thật, nên tài liệu không lệch khỏi code.

Thời gian phản hồi đo trên laptop Windows, hệ thống chạy bằng Docker Compose (2026-12-26):

| API | p95 | Mục tiêu |
|---|---|---|
| Thông tin tài khoản, 10 request đồng thời | 63 ms | < 150 ms |
| Danh sách admin, 10 request đồng thời (2 người dùng) | 72 ms | < 150 ms |
| JWKS, 10 request đồng thời | 42 ms | < 150 ms |
| Refresh, lần lượt | 47 ms | < 150 ms |
| Đăng nhập (bcrypt cost 12), lần lượt, 15 lần | 393 ms | < 500 ms |

## Tài liệu

[One-pager](docs/01-one-pager.md) → [Yêu cầu](docs/02-requirements.md) → [Thiết kế](docs/03-design.md) →
[Threat model](docs/threat-model.md) · [ADR](docs/adr/) · [Runbook](docs/runbook.md) · [Changelog](CHANGELOG.md) ·
[Báo lỗ hổng](SECURITY.md)

Tiếp theo, ở v1.0: xác thực hai lớp (TOTP) và đăng nhập bằng Google.
