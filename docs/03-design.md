# Thiết kế — Auth Login Server · mốc v0.1

- Bước: 2 (Thiết kế) · Trạng thái: **Đã duyệt toàn bộ** (Trường, 2026-12-13)
- Cập nhật 2026-12-13 từ `threat-model.md` (đã duyệt): bảng `sessions` thêm `expires_at`; khoá Redis cho thư cảnh báo; quy ước link trong email; sơ đồ 4.1, 4.2, 4.3.
- Ngày: 2026-12-13 · Dựa trên: `02-requirements.md` (đã duyệt)

| Phần | Nội dung | Trạng thái |
|---|---|---|
| 1 | Kiến trúc tổng quan, ADR 0001–0006 | **Đã duyệt** (2026-12-13) |
| 2 | Mô hình dữ liệu (ERD, migration) | **Đã duyệt** (2026-12-13) |
| 3 | Hợp đồng API (OpenAPI), mô hình lỗi | **Đã duyệt** (2026-12-13) |
| 4 | Luồng chính (sequence diagram, trạng thái tài khoản) | **Đã duyệt** (2026-12-13) |

---

## Phần 1. Kiến trúc tổng quan

### 1.1 Ngữ cảnh hệ thống

Ai và cái gì nói chuyện với Auth Login Server.

```mermaid
flowchart LR
    khach(["Khách / Người dùng<br/>(trình duyệt, SPA)"])
    admin(["Quản trị viên"])
    svc["Dịch vụ khác<br/>(resource server)"]
    auth["<b>Auth Login Server</b>"]
    mail["Máy chủ email<br/>(SMTP)"]

    khach -- "REST/JSON qua HTTPS<br/>đăng ký, đăng nhập, refresh" --> auth
    admin -- "REST/JSON qua HTTPS<br/>API quản trị" --> auth
    svc -- "GET /.well-known/jwks.json<br/>(lấy khoá công khai)" --> auth
    khach -. "gửi kèm access token" .-> svc
    auth -- "email xác minh,<br/>đặt lại mật khẩu, cảnh báo" --> mail
```

### 1.2 Thành phần triển khai (docker compose)

```mermaid
flowchart LR
    client(["Client"])
    subgraph compose["docker compose"]
        app["<b>app</b><br/>Spring Boot 4.2 · Java 25<br/>cổng 8080"]
        pg[("<b>postgres</b><br/>dữ liệu chính")]
        redis[("<b>redis</b><br/>bộ đếm giới hạn tần suất")]
        mailpit["<b>mailpit</b><br/>bắt email khi chạy local<br/>web UI :8025"]
    end
    client -- "HTTPS :8080" --> app
    app -- "JDBC" --> pg
    app -- "RESP" --> redis
    app -- "SMTP :1025" --> mailpit
```

- Ứng dụng **không giữ trạng thái** trong bộ nhớ (NFR-11): dữ liệu ở PostgreSQL, bộ đếm ở Redis, access token tự chứa thông tin.
  Vì vậy chạy nhiều bản `app` sau load balancer được.
- Mailpit chỉ có ở môi trường local (US-19, AC-19.2). Môi trường khác cấu hình SMTP thật qua biến môi trường.
- Phiên bản Java/Spring Boot theo **ADR 0002** (Java 25 + Spring Boot 4.2); PostgreSQL/Redis theo **ADR 0005**.

### 1.3 Cấu trúc bên trong ứng dụng

Theo **ADR 0006** (modular monolith, chia gói theo tính năng).

```mermaid
flowchart TB
    subgraph web["Lớp web"]
        filters["Security Filter Chain<br/>RequestIdFilter → RateLimitFilter → BearerTokenAuthenticationFilter"]
        controllers["Controllers (/api/v1/...)"]
        advice["GlobalExceptionHandler<br/>(@RestControllerAdvice → ProblemDetail)"]
    end
    subgraph features["Gói theo tính năng (mỗi gói: Controller → Service → Repository)"]
        authp["auth<br/>đăng ký, đăng nhập,<br/>xác minh email"]
        tokenp["token<br/>JWT, refresh, phiên, JWKS"]
        pwdp["password<br/>quên/đặt lại/đổi"]
        userp["user<br/>người dùng, trạng thái"]
        adminp["admin<br/>API quản trị"]
        auditp["audit<br/>nhật ký bảo mật"]
    end
    subgraph infra["Hạ tầng dùng chung"]
        rl["ratelimit<br/>(Redis)"]
        mailp["mail<br/>(SMTP, bất đồng bộ)"]
        common["common<br/>cấu hình, khoá ký, tiện ích"]
    end
    filters --> controllers --> features
    controllers -.-> advice
    filters --> rl
    authp --> userp & tokenp & mailp & auditp
    pwdp --> userp & tokenp & mailp & auditp
    adminp --> userp & tokenp & auditp
    tokenp --> userp & auditp
```

| Gói | Trách nhiệm | Story |
|---|---|---|
| `auth` | Đăng ký, đăng nhập, khoá tạm, xác minh email | US-01, 02, 03, 11 |
| `token` | Phát/kiểm JWT, refresh xoay vòng, phát hiện dùng lại, phiên, đăng xuất, JWKS, dọn token hết hạn | US-04 → 08, 18 |
| `password` | Quên, đặt lại, đổi mật khẩu; link dùng một lần | US-09, 10 |
| `user` | Thực thể người dùng, vai trò, trạng thái; thông tin tài khoản | US-08, 13 |
| `admin` | Danh sách, khoá/mở khoá, đổi vai trò | US-14 → 16 |
| `audit` | Ghi và truy vấn nhật ký bảo mật | US-17 |
| `ratelimit` | Đếm và chặn theo BR-06 | US-12 |
| `mail` | Gửi email theo mẫu, không làm hỏng request chính khi lỗi | NFR-12 |
| `common` | Cấu hình, khoá ký JWT, xử lý lỗi, `requestId`, che email trong log | NFR-03, 06, 16 |

Quy tắc phụ thuộc: các gói chỉ gọi nhau qua **service**; không gói nào dùng repository của gói khác;
`common` không phụ thuộc gói tính năng nào.

### 1.4 Đường đi của một request có xác thực

```mermaid
sequenceDiagram
    autonumber
    participant C as Client
    participant F as Security Filter Chain
    participant Ctl as Controller
    participant S as Service
    participant DB as PostgreSQL
    C->>F: GET /api/v1/me (Authorization: Bearer JWT)
    F->>F: gắn requestId, kiểm giới hạn tần suất (nếu endpoint có giới hạn)
    F->>F: kiểm chữ ký RS256 + hạn của JWT bằng khoá công khai (không truy vấn DB)
    alt token thiếu / sai / hết hạn
        F-->>C: 401 ProblemDetail
    else hợp lệ
        F->>Ctl: request kèm danh tính (sub, roles)
        Ctl->>S: gọi nghiệp vụ
        S->>DB: đọc/ghi dữ liệu
        S-->>Ctl: kết quả
        Ctl-->>C: 200 JSON (DTO, không phải entity)
    end
```

### 1.5 Các vấn đề xuyên suốt

| Vấn đề | Cách xử lý | Liên quan |
|---|---|---|
| Cấu hình và bí mật | Mọi bí mật (khoá ký JWT, mật khẩu DB, SMTP, tài khoản admin đầu tiên) đọc từ biến môi trường; repo chỉ có `.env.example` với giá trị giả | NFR-04 |
| Mô hình lỗi | Mọi lỗi trả về theo chuẩn RFC 9457 `ProblemDetail` (bản thay RFC 7807), có thêm trường `code` ổn định và `requestId`; không có stack trace | NFR-06 |
| Kiểm tra đầu vào | Bean Validation trên DTO; lỗi trả 400 kèm danh sách trường | AC-01.2 |
| Log | Log dạng JSON có cấu trúc, mỗi dòng có `requestId`; không log mật khẩu/token; email được che | NFR-03, 16 |
| Thời gian | Lưu `TIMESTAMPTZ`, xử lý và trả về theo UTC, ISO-8601 | NFR-17 |
| Gửi email | Gửi bất đồng bộ; lỗi gửi chỉ ghi log, không làm hỏng request | NFR-12 |
| Tác vụ định kỳ | Một tác vụ chạy hằng ngày dọn token/link đã hết hạn quá 30 ngày | NFR-18 |
| Tài liệu API | OpenAPI sinh từ code, xem ở Swagger UI; hợp đồng viết trước ở Phần 3 để đối chiếu | US-19 |
| Theo dõi sức khoẻ | Spring Boot Actuator, chỉ mở `health` ra ngoài | US-19 |

---

## Phần 2. Mô hình dữ liệu

Phạm vi v0.1. Bảng cho 2FA và Google (v1.0) sẽ thêm bằng migration mới khi làm tới.

### 2.1 Sơ đồ ERD

```mermaid
erDiagram
    users ||--o{ sessions : "có"
    sessions ||--|{ refresh_tokens : "gồm"
    users ||--o{ one_time_tokens : "có"
    users |o--o{ audit_logs : "liên quan"
    refresh_tokens |o--o| refresh_tokens : "replaced_by"

    users {
        uuid id PK "uuidv7()"
        varchar email UK "đã chuẩn hoá chữ thường, tối đa 254"
        varchar password_hash "bcrypt, 60 ký tự"
        varchar role "USER hoặc ADMIN"
        boolean email_verified
        int failed_login_count "sai liên tiếp"
        timestamptz locked_until "khoá tạm, NULL nếu không khoá"
        timestamptz admin_locked_at "admin khoá, NULL nếu không khoá"
        timestamptz created_at
        timestamptz updated_at
    }
    sessions {
        uuid id PK "= family của ADR 0004"
        uuid user_id FK
        varchar user_agent "tối đa 512"
        inet ip
        timestamptz created_at
        timestamptz last_used_at
        timestamptz expires_at "hạn tuyệt đối 30 ngày (BR-09)"
        timestamptz revoked_at "NULL nếu còn hiệu lực"
        varchar revoke_reason
    }
    refresh_tokens {
        uuid id PK
        uuid session_id FK
        char token_hash UK "SHA-256 dạng hex, 64 ký tự"
        timestamptz expires_at
        timestamptz used_at "đã dùng để xoay vòng"
        uuid replaced_by_id FK "token sinh ra thay nó"
        timestamptz created_at
    }
    one_time_tokens {
        uuid id PK
        uuid user_id FK
        varchar purpose "VERIFY_EMAIL hoặc RESET_PASSWORD"
        char token_hash UK "SHA-256 hex"
        timestamptz expires_at
        timestamptz used_at
        timestamptz created_at
    }
    audit_logs {
        bigint id PK "identity"
        uuid user_id FK "NULL nếu không xác định"
        varchar event_type
        inet ip
        varchar user_agent
        jsonb details "không chứa mật khẩu hay token"
        timestamptz created_at
    }
```

### 2.2 Giải thích các lựa chọn

| Lựa chọn | Lý do |
|---|---|
| **Tách bảng `sessions` khỏi `refresh_tokens`** (bản nháp gộp chung, dùng cột `family_id`) | Đây là cách hiện thực "family" của ADR 0004, không đổi quyết định. Lợi ích: thu hồi một phiên chỉ cần cập nhật **một dòng** `sessions.revoked_at`; liệt kê phiên (US-07) là đọc thẳng bảng `sessions`; user-agent/IP lưu một lần cho cả phiên. |
| **Không lưu cột trạng thái** tài khoản | Trạng thái được **suy ra** để không bao giờ lệch nhau: `admin_locked_at` có giá trị → `ADMIN_LOCKED`; `locked_until > now()` → `TEMP_LOCKED`; `email_verified` → `ACTIVE`; còn lại `UNVERIFIED` (BR-08). Mở khoá tự quay về đúng trạng thái trước (AC-15.2). |
| **Khoá tạm thì đặt lại bộ đếm về 0** | Khi sai lần thứ 5: đặt `locked_until = now() + 15 phút` và `failed_login_count = 0`. Hết khoá, người dùng có lại đủ 5 lần thử, không bị khoá ngay ở lần sai đầu tiên. |
| **Tăng bộ đếm khi đang giữ khoá dòng `users` (`FOR UPDATE`)** *(cập nhật 2026-12-25, trước là một câu `UPDATE … RETURNING`)* | Nhiều request đăng nhập sai cùng lúc phải xếp hàng nên không mất lượt đếm. Đổi cách làm vì đăng nhập đằng nào cũng phải khoá dòng này để kiểm lại mật khẩu vừa so có còn đúng không (tránh mở phiên bằng mật khẩu vừa bị đặt lại). |
| **Token chỉ lưu bản băm SHA-256** | NFR-01: lộ database cũng không dùng được token. Token ngẫu nhiên 256 bit nên SHA-256 là đủ, không cần bcrypt (bcrypt chỉ cần cho mật khẩu do người đặt, dễ đoán). |
| **`sessions.expires_at` lưu sẵn lúc đăng nhập** *(cập nhật từ threat model, 2026-12-13)* | Hạn tuyệt đối 30 ngày (BR-09). Lưu thành cột thay vì tính `created_at + 30 ngày` mỗi lần, để đổi cấu hình sau này không làm thay đổi hạn của các phiên đang có. Refresh token mới có hạn = min(now + 7 ngày, `sessions.expires_at`). |
| **Khoá chính `uuidv7()`** | UUID không đoán được thứ tự như số tự tăng (không lộ số lượng người dùng qua id), nhưng bản v7 có thời gian ở đầu nên chèn vào index nhanh như số tự tăng. Hàm `uuidv7()` có sẵn từ PostgreSQL 18. |
| **`password_hash` NOT NULL ở v0.1** | v0.1 chỉ có đăng nhập bằng mật khẩu. v1.0 (Google) sẽ có migration đổi thành cho phép NULL. |
| **`audit_logs.id` là số tự tăng** | Bảng chỉ ghi thêm, đọc theo thời gian; không lộ ra API công khai nên không cần UUID. |
| **`audit_logs.user_id` không có `ON DELETE CASCADE`** | Nhật ký bảo mật phải được giữ lại kể cả khi dữ liệu người dùng thay đổi (v0.1 chưa có xoá tài khoản). |
| **Ghi nhật ký trong cùng transaction với thay đổi** *(cập nhật 2026-12-26)* | Không có thay đổi nào được lưu mà thiếu nhật ký, và thay đổi bị huỷ thì không để lại dòng nhật ký sai. Đổi lại, nhật ký lỗi thì thao tác cũng lỗi. |
| **Email không tồn tại chỉ ghi dạng đã che** *(cập nhật 2026-12-26)* | Vẫn thấy được có người đang dò, nhưng nhật ký không giữ email của người chưa đăng ký. |

### 2.3 Ràng buộc và index

| Bảng | Ràng buộc / index | Phục vụ |
|---|---|---|
| `users` | `UNIQUE (email)`; `CHECK (role IN ('USER','ADMIN'))`; `CHECK (failed_login_count >= 0)` | đăng ký, đăng nhập |
| `sessions` | `FK user_id → users ON DELETE CASCADE`; index `(user_id) WHERE revoked_at IS NULL` | US-07, đăng xuất mọi nơi |
| `refresh_tokens` | `UNIQUE (token_hash)`; `FK session_id → sessions ON DELETE CASCADE`; index `(expires_at)` | refresh, dọn token |
| `one_time_tokens` | `UNIQUE (token_hash)`; `CHECK (purpose IN (...))`; index `(user_id, purpose) WHERE used_at IS NULL` | vô hiệu link cũ khi gửi lại |
| `audit_logs` | index `(created_at)`, `(user_id, created_at)`, `(event_type, created_at)` | US-17 lọc theo người, loại, thời gian |

### 2.4 Các giá trị liệt kê

- `sessions.revoke_reason`: `LOGOUT`, `LOGOUT_ALL`, `SESSION_REVOKED` (người dùng tự thu hồi), `PASSWORD_CHANGED`,
  `PASSWORD_RESET`, `ADMIN_LOCKED`, `ROLE_CHANGED`, `REUSE_DETECTED`.
- `audit_logs.event_type`: `REGISTERED`, `EMAIL_VERIFIED`, `LOGIN_SUCCEEDED`, `LOGIN_FAILED`, `ACCOUNT_TEMP_LOCKED`,
  `ACCOUNT_ADMIN_LOCKED`, `ACCOUNT_UNLOCKED`, `PASSWORD_RESET`, `PASSWORD_CHANGED`, `REFRESH_TOKEN_REUSE`, `ROLE_CHANGED`.

Lưu bằng `VARCHAR` + `CHECK` thay vì kiểu `ENUM` của PostgreSQL: thêm giá trị mới chỉ cần sửa `CHECK` trong migration, dễ hơn sửa `ENUM`.

### 2.5 Dữ liệu trong Redis

| Khoá | Giá trị | TTL |
|---|---|---|
| `rl:{luật}:{ip}:{cửa-sổ}` | bộ đếm (`INCR`) | bằng độ dài cửa sổ của luật |
| `rl:{luật}:{sha256(email)}:{cửa-sổ}` | bộ đếm | như trên |
| `mail:register-warning:{sha256(email)}` | đánh dấu đã gửi thư cảnh báo (`SET NX EX`) *(cập nhật từ threat model, 2026-12-13)* | 1 giờ |

Email được băm trong khoá Redis để không lưu email dạng rõ ngoài database (NFR-03). Mất dữ liệu Redis chỉ làm các bộ đếm về 0.

### 2.6 Kế hoạch migration (Flyway)

| Tệp | Nội dung | Issue |
|---|---|---|
| `V1__create_users.sql` | bảng `users` | #1 |
| `V2__create_one_time_tokens.sql` | `one_time_tokens` | #1 *(cập nhật 2026-12-25: đăng ký phải gửi link xác minh nên bảng này cần có ngay từ #1)* |
| `V3__create_sessions_and_refresh_tokens.sql` | `sessions`, `refresh_tokens` | #3 |
| `V4__create_audit_logs.sql` | `audit_logs` | #10 |

Quy tắc: migration đã chạy thì **không bao giờ sửa**; muốn đổi thì thêm tệp mới. Mỗi migration đi cùng PR của issue cần nó.
Thứ tự số chỉ theo thứ tự tạo, không phải thứ tự issue.

---

## Phần 3. Hợp đồng API và mô hình lỗi

Hợp đồng đầy đủ: [`docs/api/openapi.yaml`](api/openapi.yaml) (OpenAPI 3.1). Phần này tóm tắt và giải thích các lựa chọn.
Khi code, OpenAPI sinh ra từ code (Swagger UI) phải khớp với tệp này; lệch thì sửa một trong hai và ghi lý do trong PR.

### 3.1 Danh sách endpoint

| Phương thức | Đường dẫn | Xác thực | Thành công | Story |
|---|---|---|---|---|
| POST | `/api/v1/auth/register` | — | 202 | US-01 |
| POST | `/api/v1/auth/verify-email` | — | 204 | US-02 |
| POST | `/api/v1/auth/resend-verification` | — | 202 | US-02 |
| POST | `/api/v1/auth/login` | — | 200 + cookie | US-03, 11 |
| POST | `/api/v1/auth/refresh` | cookie | 200 + cookie | US-04, 05 |
| POST | `/api/v1/auth/logout` | cookie | 204 | US-06 |
| POST | `/api/v1/auth/logout-all` | Bearer | 204 | US-06 |
| POST | `/api/v1/auth/forgot-password` | — | 202 | US-09 |
| POST | `/api/v1/auth/reset-password` | — | 204 | US-09 |
| GET | `/api/v1/me` | Bearer | 200 | US-08 |
| POST | `/api/v1/me/change-password` | Bearer | 204 | US-10 |
| GET | `/api/v1/me/sessions` | Bearer | 200 | US-07 |
| DELETE | `/api/v1/me/sessions/{sessionId}` | Bearer | 204 | US-07 |
| GET | `/api/v1/admin/users` | Bearer + ADMIN | 200 | US-14 |
| POST | `/api/v1/admin/users/{userId}/lock` | Bearer + ADMIN | 204 | US-15 |
| POST | `/api/v1/admin/users/{userId}/unlock` | Bearer + ADMIN | 204 | US-15 |
| PUT | `/api/v1/admin/users/{userId}/role` | Bearer + ADMIN | 204 | US-16 |
| GET | `/api/v1/admin/audit-logs` | Bearer + ADMIN | 200 | US-17 |
| GET | `/.well-known/jwks.json` | — | 200 | US-18 |
| GET | `/actuator/health` | — | 200 | US-19 |

### 3.2 Quy ước và lý do

| Quy ước | Lý do |
|---|---|
| Tiền tố `/api/v1` | Sau này đổi hợp đồng không tương thích thì thêm `/api/v2`, client cũ vẫn chạy. JWKS nằm ngoài tiền tố vì `/.well-known/` là đường dẫn chuẩn (RFC 8615). |
| Mọi thao tác thay đổi dữ liệu dùng `POST`/`PUT`/`DELETE`, không bao giờ dùng `GET` | Link trong email **không** gọi thẳng API: trình quét link của dịch vụ email có thể tự mở link và "tiêu" mất mã dùng một lần. Link trỏ tới trang frontend, trang đó gọi `POST` kèm mã. v0.1 chưa có frontend → thử bằng Swagger, lấy mã từ Mailpit. |
| Đăng ký, quên mật khẩu, gửi lại xác minh luôn trả **202** | Chống dò email (Q1, NFR-02). 202 nghĩa là "đã nhận, sẽ xử lý", không khẳng định email có tồn tại. |
| Phản hồi chứa token có `Cache-Control: no-store` | Không để trình duyệt/proxy lưu token (khuyến nghị của RFC 6749). |
| `logout`, `lock`, `unlock` gọi lặp lại vẫn trả 204 | Idempotent: client gửi lại do mạng chập chờn không bị lỗi khó hiểu. |
| Đổi vai trò dùng `PUT …/role` | Ghi đè hẳn một giá trị → idempotent đúng nghĩa `PUT`. |
| Xem/xoá phiên của người khác trả **404**, không phải 403 | Không xác nhận cho kẻ dò rằng id đó tồn tại. |
| Phân trang `page` (từ 0) + `size` (mặc định 20, tối đa 100); trả `content`, `page`, `size`, `totalElements`, `totalPages` | Tự định nghĩa DTO trang thay vì trả thẳng `Page` của Spring: hợp đồng ổn định, không phụ thuộc phiên bản thư viện. |
| Request body từ chối trường lạ (`additionalProperties: false`) | Tránh mass assignment, ví dụ gửi kèm `"role": "ADMIN"` khi đăng ký. |
| Link trong email dựng từ `FRONTEND_URL` cấu hình, mã nằm sau `#` (ví dụ `{FRONTEND_URL}/reset-password#token=...`) *(cập nhật từ threat model, 2026-12-13)* | Chặn host header injection (link không bao giờ lấy domain từ request); phần sau `#` không được trình duyệt gửi lên server và không lọt vào header `Referer`. |
| Mật khẩu khi **đăng nhập** chỉ kiểm không rỗng, ≤ 128 ký tự | Không lộ quy tắc mật khẩu qua lỗi đăng nhập; giới hạn độ dài để chặn gửi chuỗi cực dài làm tốn CPU bcrypt. |

### 3.3 Bổ sung claim `sid` vào access token

Đổi mật khẩu phải "giữ phiên hiện tại, thu hồi phiên khác" (AC-10.1) và danh sách phiên phải đánh dấu "phiên hiện tại"
(AC-07.1). Access token cần cho biết nó thuộc phiên nào → thêm claim **`sid`** (id trong bảng `sessions`).
Đây là bổ sung cho ADR 0003, đã ghi vào mục "Bổ sung" của ADR đó; Trường đã duyệt cùng Phần 3 (2026-12-13).

### 3.4 Mô hình lỗi

Mọi lỗi là `application/problem+json` theo RFC 9457:

```json
{
  "type": "about:blank",
  "title": "Unauthorized",
  "status": 401,
  "detail": "Email hoặc mật khẩu không đúng",
  "instance": "/api/v1/auth/login",
  "code": "INVALID_CREDENTIALS",
  "requestId": "01JF3Q8Z6M2V7K4T9N5R1C0XAB"
}
```

- `code` là chuỗi **ổn định** để client xử lý (không dựa vào `detail`, vì câu chữ có thể đổi).
- `requestId` trùng với log phía server → người dùng báo lỗi kèm mã này là tra được log.
- Lỗi 500 chỉ trả `code: INTERNAL_ERROR` và `requestId`, không có chi tiết bên trong (NFR-06).

| `code` | HTTP | Khi nào |
|---|---|---|
| `VALIDATION_ERROR` | 400 | Dữ liệu sai; có mảng `errors` gồm `field` + `message` |
| `INVALID_OR_EXPIRED_TOKEN` | 400 | Mã xác minh/đặt lại sai, hết hạn, đã dùng |
| `WRONG_PASSWORD` | 400 | Mật khẩu hiện tại sai khi đổi mật khẩu |
| `INVALID_CREDENTIALS` | 401 | Sai email hoặc mật khẩu |
| `UNAUTHORIZED` | 401 | Thiếu/sai/hết hạn access token |
| `INVALID_REFRESH_TOKEN` | 401 | Refresh token không dùng được (mọi lý do); cookie bị xoá |
| `FORBIDDEN` | 403 | Không đủ quyền |
| `NOT_FOUND` | 404 | Không tìm thấy, kể cả tài nguyên của người khác |
| `SELF_MODIFICATION` | 409 | Admin tự khoá/tự hạ quyền |
| `ACCOUNT_LOCKED` | 423 | Tài khoản bị khoá; có `lockedUntil` nếu là khoá tạm |
| `TOO_MANY_REQUESTS` | 429 | Vượt giới hạn; header `Retry-After` |
| `INTERNAL_ERROR` | 500 | Lỗi không lường trước |

`INVALID_REFRESH_TOKEN` cố ý gộp mọi lý do (hết hạn, đã dùng, phiên bị thu hồi, tài khoản bị khoá) thành một: client chỉ
cần biết "đăng nhập lại", còn lý do thật ghi vào log và nhật ký bảo mật.

---

## Phần 4. Các luồng chính

Mỗi sơ đồ chỉ vẽ phần quyết định đúng/sai của luồng; chi tiết kiểm tra đầu vào và ghi nhật ký được nói ở chú thích.

### 4.1 Đăng ký (US-01)

```mermaid
sequenceDiagram
    autonumber
    participant C as Client
    participant RL as RateLimitFilter
    participant A as AuthService
    participant DB as PostgreSQL
    participant M as MailService (bất đồng bộ)
    C->>RL: POST /auth/register {email, password}
    RL->>RL: kiểm 5 lần/giờ/IP (Redis)
    RL->>A: register(email đã chuẩn hoá, password)
    A->>DB: tìm user theo email
    alt email chưa tồn tại
        A->>A: bcrypt(password, cost 12)
        A->>DB: INSERT users (USER, chưa xác minh)
        A->>DB: INSERT one_time_tokens (VERIFY_EMAIL, sha256, 24 giờ)
        A->>DB: INSERT audit_logs (REGISTERED)
        A-)M: gửi email chứa link xác minh (mã gốc)
    else email đã tồn tại
        A->>A: bcrypt với hash giả (để thời gian phản hồi tương đương nhánh trên)
        opt chưa gửi cảnh báo cho email này trong 1 giờ qua (Redis SET NX)
            A-)M: gửi thư cảnh báo "có người thử đăng ký bằng email của bạn"
        end
    end
    A-->>C: 202 Accepted (giống hệt nhau ở cả hai nhánh)
```

Chú thích: gửi email **sau khi transaction commit** (sự kiện `@TransactionalEventListener(AFTER_COMMIT)`), để không gửi
link cho tài khoản mà transaction bị huỷ. Gửi lỗi chỉ ghi log (NFR-12).

### 4.2 Đăng nhập (US-03, US-11)

```mermaid
sequenceDiagram
    autonumber
    participant C as Client
    participant RL as RateLimitFilter
    participant A as AuthService
    participant T as TokenService
    participant DB as PostgreSQL
    C->>RL: POST /auth/login {email, password}
    RL->>RL: kiểm 20 lần/phút/IP
    RL->>A: login(email, password, ip, userAgent)
    A->>DB: tìm user theo email
    A->>A: bcrypt.matches (dùng hash giả nếu không có user, để thời gian tương đương)
    alt không có user
        A-->>C: 401 INVALID_CREDENTIALS
    else đang bị khoá và sai mật khẩu
        A-->>C: 401 INVALID_CREDENTIALS (không tăng bộ đếm)
    else đang bị khoá và đúng mật khẩu
        A-->>C: 423 ACCOUNT_LOCKED (+ lockedUntil nếu khoá tạm)
    else sai mật khẩu
        A->>DB: failed_login_count + 1, đang giữ khoá dòng (lần thứ 5 → locked_until = now + 15 phút, đếm về 0)
        A->>DB: INSERT audit_logs (LOGIN_FAILED / ACCOUNT_TEMP_LOCKED)
        A-->>C: 401 INVALID_CREDENTIALS
    else đúng mật khẩu
        A->>DB: failed_login_count = 0
        A->>T: issueTokens(user, ip, userAgent)
        T->>DB: INSERT sessions (expires_at = now + 30 ngày) + INSERT refresh_tokens (sha256, 7 ngày)
        T->>T: ký JWT RS256 (sub, roles, sid, 15 phút)
        A->>DB: INSERT audit_logs (LOGIN_SUCCEEDED)
        A-->>C: 200 {accessToken} + Set-Cookie refresh_token + Cache-Control no-store
    end
```

Chú thích quan trọng: nhánh "sai mật khẩu" trả lỗi nhưng **bộ đếm vẫn phải được lưu**. Nếu service ném exception bên trong
`@Transactional` thì Spring sẽ rollback luôn câu `UPDATE` → kẻ tấn công đoán mãi không bị khoá. Cách làm: service trả về
kết quả (ví dụ `LoginResult.Failed`) để transaction commit, controller mới đổi kết quả thành 401. Phải có test cho đúng điểm này.

Vì sao khi đang bị khoá vẫn so mật khẩu *(cập nhật từ threat model, 2026-12-13)*: chỉ người biết mật khẩu mới thấy 423, nên kẻ dò không phân biệt được
"email có thật đang bị khoá" với "email không tồn tại" (TQ1). Lần sai trong lúc khoá không cộng vào bộ đếm.

### 4.3 Refresh, xoay vòng và phát hiện dùng lại (US-04, US-05)

```mermaid
sequenceDiagram
    autonumber
    participant C as Client
    participant T as TokenService
    participant DB as PostgreSQL
    C->>T: POST /auth/refresh (cookie R1)
    T->>DB: SELECT refresh_token theo sha256(R1) kèm session, user ... FOR UPDATE
    alt không tìm thấy hoặc hết hạn
        T-->>C: 401 INVALID_REFRESH_TOKEN + xoá cookie
    else R1 đã dùng rồi (bị gửi lại)
        T->>DB: sessions.revoked_at = now, reason = REUSE_DETECTED
        T->>DB: INSERT audit_logs (REFRESH_TOKEN_REUSE)
        T-->>C: 401 INVALID_REFRESH_TOKEN + xoá cookie
    else phiên đã thu hồi, phiên quá hạn tuyệt đối 30 ngày, hoặc tài khoản bị khoá
        T-->>C: 401 INVALID_REFRESH_TOKEN + xoá cookie
    else hợp lệ
        T->>DB: R1.used_at = now, INSERT R2 cùng session (hạn = min(now + 7 ngày, sessions.expires_at)), R1.replaced_by_id = R2
        T->>DB: sessions.last_used_at = now
        T->>T: ký access token mới (cùng sid)
        T-->>C: 200 {accessToken} + Set-Cookie R2
    end
```

Chú thích: `FOR UPDATE` khoá dòng R1, nên hai request refresh đồng thời bằng cùng R1 sẽ xếp hàng: request đầu xoay thành R2,
request sau thấy R1 "đã dùng" → coi là dùng lại (hạn chế đã ghi ở ADR 0004). Nhánh "dùng lại" cũng trả lỗi nhưng thu hồi phiên
**phải được commit** (cùng lý do như 4.2).

### 4.4 Quên và đặt lại mật khẩu (US-09)

```mermaid
sequenceDiagram
    autonumber
    participant C as Client
    participant P as PasswordService
    participant DB as PostgreSQL
    participant M as MailService
    C->>P: POST /auth/forgot-password {email}
    P->>DB: tìm user theo email
    opt user tồn tại
        P->>DB: vô hiệu các mã RESET_PASSWORD còn hiệu lực
        P->>DB: INSERT one_time_tokens (RESET_PASSWORD, sha256, 30 phút)
        P-)M: gửi link đặt lại (sau commit)
    end
    P-->>C: 202 (luôn luôn)
    Note over C,M: người dùng mở link → trang frontend gọi tiếp
    C->>P: POST /auth/reset-password {token, newPassword}
    P->>DB: tìm mã theo sha256(token) ... FOR UPDATE
    alt sai / hết hạn / đã dùng
        P-->>C: 400 INVALID_OR_EXPIRED_TOKEN
    else hợp lệ
        P->>DB: một transaction: password_hash mới, used_at = now, thu hồi mọi sessions (PASSWORD_RESET), failed_login_count = 0, locked_until = NULL
        P->>DB: INSERT audit_logs (PASSWORD_RESET)
        P-)M: email thông báo đã đổi mật khẩu
        P-->>C: 204
    end
```

### 4.5 Quản trị viên khoá tài khoản (US-15)

```mermaid
sequenceDiagram
    autonumber
    participant Ad as Admin
    participant F as Security Filter
    participant S as AdminService
    participant DB as PostgreSQL
    Ad->>F: POST /admin/users/{id}/lock (Bearer)
    F->>F: kiểm JWT + vai trò ADMIN
    alt không phải ADMIN
        F-->>Ad: 403 FORBIDDEN
    else là ADMIN
        F->>S: lock(adminId, userId)
        alt userId = adminId
            S-->>Ad: 409 SELF_MODIFICATION
        else không tìm thấy
            S-->>Ad: 404 NOT_FOUND
        else hợp lệ
            S->>DB: admin_locked_at = now (giữ nguyên nếu đã khoá)
            S->>DB: thu hồi mọi sessions (ADMIN_LOCKED)
            S->>DB: INSERT audit_logs (ACCOUNT_ADMIN_LOCKED, details: adminId)
            S-->>Ad: 204
        end
    end
```

Chú thích: access token người bị khoá đang cầm vẫn dùng được tối đa 15 phút (NFR-07); refresh thì bị chặn ngay.

### 4.6 Trạng thái tài khoản (BR-08)

```mermaid
stateDiagram-v2
    [*] --> UNVERIFIED: đăng ký
    [*] --> ACTIVE: admin đầu tiên khi khởi động
    UNVERIFIED --> ACTIVE: xác minh email
    UNVERIFIED --> TEMP_LOCKED: sai mật khẩu 5 lần
    ACTIVE --> TEMP_LOCKED: sai mật khẩu 5 lần
    TEMP_LOCKED --> ACTIVE: hết 15 phút hoặc đặt lại mật khẩu (nếu đã xác minh)
    TEMP_LOCKED --> UNVERIFIED: hết 15 phút hoặc đặt lại mật khẩu (nếu chưa xác minh)
    UNVERIFIED --> ADMIN_LOCKED: admin khoá
    ACTIVE --> ADMIN_LOCKED: admin khoá
    TEMP_LOCKED --> ADMIN_LOCKED: admin khoá
    ADMIN_LOCKED --> ACTIVE: admin mở khoá (nếu đã xác minh)
    ADMIN_LOCKED --> UNVERIFIED: admin mở khoá (nếu chưa xác minh)
```

Trạng thái không lưu thành cột mà suy ra từ dữ liệu (xem 2.2), nên các mũi tên trên là kết quả của việc đổi các cột
`email_verified`, `locked_until`, `admin_locked_at`.

Đặt lại mật khẩu (luồng 4.4) không gỡ khoá của admin: tài khoản `ADMIN_LOCKED` đổi được mật khẩu nhưng vẫn không đăng nhập được.
