# Threat model (STRIDE) — Auth Login Server · mốc v0.1

- Bước: 3 (Threat model) · Trạng thái: **Đã duyệt** (Trường, 2026-12-13; TQ1 và TQ2 chọn (b); 4 bổ sung ở mục 5 được chấp nhận)
- Ngày: 2026-12-13 · Dựa trên: `02-requirements.md`, `03-design.md`, ADR 0001–0006 (đều đã duyệt)
- Mục đích: liệt kê cách hệ thống có thể bị tấn công, và với mỗi cách thì thiết kế chặn ở đâu, test ở đâu.

**STRIDE:** **S**poofing (giả mạo danh tính) · **T**ampering (sửa dữ liệu) · **R**epudiation (chối bỏ hành động) ·
**I**nformation disclosure (lộ thông tin) · **D**enial of service (làm tê liệt) · **E**levation of privilege (leo thang quyền).

**Trạng thái của biện pháp:** ✅ đã có trong thiết kế đã duyệt · 🆕 bổ sung từ tài liệu này (đã duyệt, đã ghi ngược vào yêu cầu/thiết kế) ·
🛠 làm ở Sprint 0 (hạ tầng/CI) · ⚠️ chấp nhận rủi ro (có lý do).

## 1. Tài sản cần bảo vệ

| Tài sản | Vì sao quan trọng |
|---|---|
| Mật khẩu người dùng | Người dùng hay dùng lại mật khẩu ở nơi khác |
| Khoá riêng ký JWT | Lộ là kẻ tấn công tự ký được token của bất kỳ ai, kể cả ADMIN |
| Refresh token, mã xác minh/đặt lại | Lấy được là chiếm được tài khoản |
| Vai trò ADMIN | Khoá/mở khoá, đổi quyền mọi người dùng |
| Danh sách email đã đăng ký | Dữ liệu cá nhân; dùng để tấn công nhắm mục tiêu |
| Nhật ký bảo mật | Bằng chứng điều tra sự cố |

## 2. Sơ đồ luồng dữ liệu và ranh giới tin cậy

```mermaid
flowchart LR
    subgraph internet["Internet — không tin cậy"]
        user(["Người dùng / kẻ tấn công"])
        svc["Dịch vụ khác"]
    end
    subgraph host["docker compose — tin cậy"]
        app["app (Spring Boot)"]
        pg[("PostgreSQL")]
        redis[("Redis")]
        mail["SMTP / Mailpit"]
    end
    subgraph secrets["Bí mật — chỉ app đọc"]
        key["Khoá riêng JWT"]
        env["Mật khẩu DB, SMTP, admin đầu tiên"]
    end
    user -- "TB1: HTTPS, dữ liệu do người dùng gửi" --> app
    svc -- "TB1: lấy JWKS" --> app
    app -- "TB2: JDBC" --> pg
    app -- "TB2: RESP" --> redis
    app -- "TB3: email đi ra ngoài" --> mail
    key -.-> app
    env -.-> app
```

- **TB1** (Internet → app): mọi thứ qua đây đều có thể bị giả mạo. Đây là nơi tập trung kiểm tra.
- **TB2** (app → dữ liệu): DB và Redis không mở cổng ra ngoài (trừ máy dev).
- **TB3** (app → email): nội dung email ra khỏi hệ thống, có thể bị đọc ở hộp thư người nhận.

## 3. Bảng STRIDE theo luồng

### 3.1 Đăng ký và xác minh email

| Luồng / thành phần | STRIDE | Mối đe dọa | Biện pháp | Trạng thái |
|---|---|---|---|---|
| Đăng ký | S | Đăng ký bằng email của người khác | Chỉ được coi là đã xác minh khi mở link trong email đó (US-02) | ✅ |
| Đăng ký | I | Dò email đã đăng ký qua nội dung phản hồi | Luôn trả 202 giống nhau (Q1, AC-01.3) | ✅ |
| Đăng ký | I | Dò email qua **thời gian phản hồi**: nhánh "email đã tồn tại" không chạy bcrypt nên nhanh hơn rõ rệt | Nhánh email đã tồn tại cũng chạy bcrypt (với hash giả) để thời gian tương đương; email gửi bất đồng bộ nên không ảnh hưởng thời gian | 🆕 |
| Đăng ký | D | Dùng chức năng đăng ký để **dội thư cảnh báo** vào hộp thư nạn nhân (gửi đăng ký lặp lại bằng email của họ từ nhiều IP) | Tối đa 1 thư cảnh báo / email / giờ (đếm trong Redis); vượt thì vẫn trả 202 nhưng không gửi | 🆕 |
| Đăng ký | T/E | Gửi kèm `"role": "ADMIN"` (mass assignment) | DTO chỉ có email, password; từ chối trường lạ (Phần 3.2) | ✅ |
| Xác minh email | S | Đoán mã xác minh | Mã ngẫu nhiên 256 bit, 24 giờ, dùng một lần | ✅ |
| Xác minh email | I | Mã bị "tiêu" hoặc lộ do trình quét link mở link | Link trỏ tới frontend, frontend gọi `POST` (Phần 3.2) | ✅ |

### 3.2 Đăng nhập

| Luồng / thành phần | STRIDE | Mối đe dọa | Biện pháp | Trạng thái |
|---|---|---|---|---|
| Đăng nhập | S | Đoán mật khẩu (brute force), thử danh sách mật khẩu bị lộ (credential stuffing) | Giới hạn 20 lần/phút/IP; khoá tạm sau 5 lần sai; bcrypt cost 12 | ✅ |
| Đăng nhập | S | Đoán mật khẩu nhưng bộ đếm bị rollback (lỗi `@Transactional`) | Service trả kết quả thay vì ném exception; test riêng (Phần 4.2) | ✅ |
| Đăng nhập | I | Dò email qua thông báo/thời gian | Cùng thông báo 401; bcrypt hash giả khi không có user (AC-03.2) | ✅ |
| Đăng nhập | I | Dò email qua **phản hồi 423**: thử sai 5 lần với một email; email có thật sẽ bị khoá → 423, email không có thì mãi 401 | TQ1 (b): đang bị khoá mà **sai** mật khẩu → 401 như thường; chỉ **đúng** mật khẩu mới trả 423 | 🆕 |
| Đăng nhập | D | Cố ý nhập sai để **khoá tài khoản người khác** | Khoá chỉ 15 phút; chủ tài khoản đặt lại mật khẩu là gỡ khoá; chủ nhận email cảnh báo | ⚠️ |
| Đăng nhập | D | Gửi mật khẩu rất dài làm bcrypt tốn CPU | Giới hạn 128 ký tự ở đăng nhập, 64 ký tự / 72 byte ở đăng ký; giới hạn tần suất | ✅ |
| Access token | T | Sửa payload JWT (đổi `roles`, `sub`) | Kiểm chữ ký RS256 mỗi request | ✅ |
| Access token | T | Tấn công **nhầm thuật toán** (đổi header `alg` thành `none` hoặc `HS256` dùng khoá công khai làm khoá bí mật) | Decoder chỉ chấp nhận đúng RS256 với khoá công khai đã cấu hình; test với token `alg=none` và `HS256` phải bị từ chối | 🆕 (test) |
| Đăng nhập | R | Người dùng chối đã đăng nhập / admin chối đã thao tác | Nhật ký bảo mật có thời điểm, IP, user-agent; `requestId` khớp log | ✅ |

### 3.3 Refresh token và phiên

| Luồng / thành phần | STRIDE | Mối đe dọa | Biện pháp | Trạng thái |
|---|---|---|---|---|
| Refresh token | I | Lấy cắp qua XSS | Cookie `HttpOnly`; không bao giờ trả trong body (ADR 0004) | ✅ |
| Refresh token | S | Dùng refresh token bị đánh cắp | Xoay vòng + phát hiện dùng lại → thu hồi cả phiên (US-05) | ✅ |
| Refresh token | I | Lộ database → dùng được token | DB chỉ lưu SHA-256 | ✅ |
| `/auth/refresh`, `/auth/logout` | T | **CSRF**: trang độc hại khiến trình duyệt nạn nhân gửi request kèm cookie | `SameSite=Strict` (cookie không đi kèm request từ site khác); CORS chỉ cho origin trong danh sách | ✅ / 🛠 (cấu hình CORS) |
| Refresh token | I | Token lộ qua log/proxy | Không log token; `Cache-Control: no-store`; cookie `Secure` | ✅ |
| Phiên | S | Phiên bị đánh cắp mà không ai phát hiện có thể được **gia hạn mãi** (mỗi lần refresh lại thêm 7 ngày) | TQ2 (b): hạn tuyệt đối 30 ngày cho mỗi phiên (BR-09) | 🆕 |
| Phiên | E | Xem/thu hồi phiên của người khác (IDOR) | Chỉ truy vấn phiên theo `user_id` của token; không thấy thì 404 (AC-07.3) | ✅ |
| Bảng token | D | Bảng phình to | Tác vụ dọn hằng ngày (NFR-18) | ✅ |
| Access token | S | Token đã phát vẫn dùng được sau khi khoá/đăng xuất | Hạn 15 phút; ghi trong README | ⚠️ (NFR-07) |

### 3.4 Quên và đặt lại mật khẩu

| Luồng / thành phần | STRIDE | Mối đe dọa | Biện pháp | Trạng thái |
|---|---|---|---|---|
| Quên mật khẩu | I | Dò email | Luôn 202 | ✅ |
| Quên mật khẩu | D | Dội email đặt lại vào nạn nhân | 3 lần/giờ/email, 10 lần/giờ/IP | ✅ |
| Link đặt lại | S | **Host header injection**: kẻ tấn công gửi request với `Host: attacker.com`, link trong email nạn nhân trỏ về site kẻ tấn công, nạn nhân bấm là lộ mã | Link luôn dựng từ cấu hình `FRONTEND_URL`, **không bao giờ** từ header của request | 🆕 |
| Mã đặt lại | S | Đoán mã | 256 bit, 30 phút, dùng một lần, khoá dòng khi dùng | ✅ |
| Mã đặt lại | I | Mã lộ qua header `Referer` khi trang frontend tải tài nguyên bên ngoài | Mã đặt trong `#fragment` của link (không gửi lên server, không vào `Referer`); trang frontend đặt `Referrer-Policy: no-referrer` (ghi chú cho frontend, ngoài phạm vi v0.1) | 🆕 |
| Đặt lại thành công | E | Kẻ đã chiếm phiên vẫn ở lại sau khi chủ đổi mật khẩu | Thu hồi mọi phiên (AC-09.2) | ✅ |

### 3.5 Quản trị

| Luồng / thành phần | STRIDE | Mối đe dọa | Biện pháp | Trạng thái |
|---|---|---|---|---|
| API `/admin/**` | E | USER gọi API admin | Kiểm vai trò ở cấu hình bảo mật theo URL **và** ở từng method (`@PreAuthorize`), test cho từng endpoint | ✅ |
| Đổi vai trò | E | Token cũ vẫn mang vai trò cũ | Thu hồi mọi phiên khi đổi vai trò; access token cũ hết hạn sau ≤ 15 phút | ✅ / ⚠️ |
| Admin | D | Admin tự khoá/tự hạ quyền → hệ thống mất admin | Trả 409 (FR, AC-15.3, AC-16.2) | ✅ |
| Admin | R | Admin chối đã khoá ai đó | Nhật ký ghi `adminId` trong `details` | ✅ |
| Danh sách người dùng | I | Lộ dữ liệu quá mức cần | DTO riêng cho admin, không có `password_hash`, không có token | ✅ |

### 3.6 Khoá ký, cấu hình, hạ tầng và chuỗi cung ứng

| Luồng / thành phần | STRIDE | Mối đe dọa | Biện pháp | Trạng thái |
|---|---|---|---|---|
| Khoá riêng JWT | I | Lộ khoá qua repo, image, log | Chỉ đọc từ biến môi trường/tệp gắn vào; gitleaks ở pre-commit và CI; không nằm trong image; không log | ✅ / 🛠 |
| Khoá riêng JWT | S | Khoá bị lộ, cần thay gấp | Hỗ trợ nhiều `kid`; quy trình thay khoá ghi trong runbook | ✅ / 🛠 (runbook) |
| Bí mật nói chung | I | Mật khẩu DB, SMTP nằm trong repo | `.env.example` chỉ có giá trị giả; `.env` trong `.gitignore`; gitleaks | 🛠 |
| Dependency | E/T | Thư viện có lỗ hổng đã biết | Quét dependency + SAST trong CI; ghim phiên bản; thêm dependency phải nêu lý do | 🛠 |
| Docker image | E | Container chạy bằng root; image có lỗ hổng | Multi-stage build, base image nhỏ, user không phải root; Trivy quét image | 🛠 |
| PostgreSQL / Redis | I/T | Cổng mở ra ngoài, mật khẩu mặc định | Không publish cổng ngoài máy dev; mật khẩu từ biến môi trường; Redis có mật khẩu | 🛠 |
| Redis | D | Redis hỏng | Cho qua + cảnh báo; khoá tài khoản vẫn hoạt động (Q3) | ⚠️ |
| Actuator | I | Lộ cấu hình, biến môi trường qua `/actuator/*` | Chỉ mở `health`, không hiện chi tiết cho người ngoài | ✅ |
| Lỗi 500 | I | Stack trace lộ cấu trúc bên trong | ProblemDetail chung chung + `requestId` (NFR-06) | ✅ |
| Log | T | **Log injection**: user-agent/email chứa ký tự xuống dòng để giả dòng log | Log JSON có cấu trúc (giá trị được escape), không nối chuỗi | ✅ |
| Truy vấn DB | T | SQL injection | Chỉ dùng truy vấn tham số hoá (JPA/Spring Data); không nối chuỗi SQL; SAST | ✅ / 🛠 |
| HTTP | I | Thiếu header bảo mật | `X-Content-Type-Options`, `X-Frame-Options: DENY`, HSTS khi chạy HTTPS (Spring Security mặc định) | ✅ |

## 4. Câu hỏi đã chốt (2026-12-13: chọn (b) cho cả hai)

| # | Câu hỏi | Phương án | Đã chọn và lý do |
|---|---|---|---|
| TQ1 | Phản hồi 423 làm lộ email có tồn tại (sau 5 lần thử sai). Xử lý thế nào? | (a) Giữ như AC-03.4: bị khoá thì luôn 423 · (b) Bị khoá mà **sai** mật khẩu → 401 như thường; chỉ khi **đúng** mật khẩu mới trả 423 kèm thời điểm mở | **(b)**: muốn biết tài khoản bị khoá thì phải biết mật khẩu, nên kẻ dò không học được gì; chủ thật vẫn thấy lý do. Phải sửa AC-03.4. Đổi lại, khi đang khoá vẫn chạy bcrypt (đã có giới hạn tần suất chặn lạm dụng). |
| TQ2 | Phiên có được gia hạn mãi không? | (a) Giữ như thiết kế: mỗi lần refresh thêm 7 ngày, không giới hạn · (b) Thêm **hạn tuyệt đối 30 ngày** tính từ lúc đăng nhập; quá hạn phải đăng nhập lại | **(b)**: phiên bị đánh cắp không sống mãi; chi phí nhỏ (so sánh `sessions.created_at` khi refresh, refresh token mới không vượt quá hạn phiên). Phải thêm một quy tắc nghiệp vụ (BR-09) và một AC. |

## 5. Bổ sung thiết kế (đã duyệt cùng tài liệu này)

1. Đăng ký: nhánh email đã tồn tại cũng chạy bcrypt hash giả (cân bằng thời gian).
2. Đăng ký: tối đa 1 thư cảnh báo / email / giờ.
3. Test bắt buộc: token `alg=none` và `alg=HS256` phải bị từ chối.
4. Link trong email dựng từ `FRONTEND_URL` cấu hình, không từ header request; mã nằm trong `#fragment`.

Các mục trên và câu trả lời TQ1–TQ2 đã được ghi ngược vào `02-requirements.md` / `03-design.md`
(kèm dòng "cập nhật từ threat model") để tài liệu không mâu thuẫn nhau.

## 6. Đối chiếu OWASP ASVS

NFR-05 ghi số chương theo ASVS 4.0 (V2, V3). ASVS 5.0 (phát hành 2025) đã đánh số lại; dự án dùng **ASVS 5.0**,
tham chiếu theo tên chương: *Authentication*, *Session Management*, *Self-contained Tokens*.
Danh sách đối chiếu chi tiết từng mục sẽ làm ở Sprint 0 khi có code để chỉ vào (tệp `docs/asvs-checklist.md`), vì một
checklist chỉ có giá trị khi mỗi dòng trỏ được tới code hoặc test cụ thể.
