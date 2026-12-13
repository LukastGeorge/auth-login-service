# Yêu cầu — Auth Login Server · mốc v0.1 (MVP)

- Bước: 1 (Yêu cầu) · Trạng thái: **Đã duyệt** (Trường, 2026-12-13; Q1–Q3 theo khuyến nghị)
- Ngày: 2026-12-11 · Dựa trên: `01-one-pager.md` (đã duyệt), bản nháp SRS v0.1 (đã xoá 2026-12-13; nội dung cần thiết đã chuyển vào tài liệu này)
- Cập nhật 2026-12-13 từ `threat-model.md` (đã duyệt): BR-09, AC-01.5, AC-01.6, AC-03.4, AC-04.4, AC-11.1, AC-18.2, NFR-19.
- Phạm vi: chỉ v0.1. 2FA và đăng nhập Google (v1.0) sẽ có tài liệu yêu cầu riêng.

## 1. Vai trò

| Vai trò | Mô tả |
|---|---|
| Khách | Chưa đăng nhập |
| Người dùng | Đã đăng nhập, vai trò `USER` |
| Quản trị viên | Đã đăng nhập, vai trò `ADMIN`; có mọi quyền của Người dùng |
| Dịch vụ khác | Backend khác, tự kiểm access token |
| Người vận hành | Người chạy hệ thống (dev, nhà tuyển dụng thử repo, Tech Lead) |

## 2. Quy tắc nghiệp vụ (giá trị mặc định, cấu hình được)

| Mã | Quy tắc |
|---|---|
| BR-01 | Email được cắt khoảng trắng và chuyển chữ thường trước khi lưu và so sánh |
| BR-02 | Mật khẩu: 8–64 ký tự, tối đa 72 byte UTF-8 (giới hạn của bcrypt), không trùng email |
| BR-03 | Access token sống **15 phút**; refresh token sống **7 ngày** |
| BR-04 | Link xác minh email sống **24 giờ**; link đặt lại mật khẩu sống **30 phút**; mỗi link dùng **một lần** |
| BR-05 | Sai mật khẩu **5 lần liên tiếp** → khoá tạm **15 phút** |
| BR-06 | Giới hạn tần suất: đăng nhập 20 lần/phút/IP · đăng ký 5 lần/giờ/IP · quên mật khẩu & gửi lại xác minh 3 lần/giờ/email và 10 lần/giờ/IP |
| BR-07 | Một "phiên" = một chuỗi refresh token sinh ra từ một lần đăng nhập (một thiết bị) |
| BR-08 | Tài khoản có 4 trạng thái: `UNVERIFIED`, `ACTIVE`, `TEMP_LOCKED`, `ADMIN_LOCKED` |
| BR-09 | Mỗi phiên có **hạn tuyệt đối 30 ngày** tính từ lúc đăng nhập; refresh không gia hạn quá mốc này *(cập nhật từ threat model, 2026-12-13)* |

## 3. User stories

Độ ưu tiên: **M** = Must (bắt buộc cho v0.1) · **S** = Should (nên có, có thể lùi sang v0.2).

### E1. Đăng ký và đăng nhập

**US-01 Đăng ký (M)** — *Là Khách, tôi muốn tạo tài khoản bằng email và mật khẩu để dùng ứng dụng.*
- AC-01.1 Given email chưa tồn tại, When đăng ký với mật khẩu hợp lệ, Then trả 202, tài khoản `UNVERIFIED` được tạo và một email xác minh được gửi.
- AC-01.2 Given mật khẩu vi phạm BR-02, When đăng ký, Then trả 400 chỉ rõ trường `password`; không tạo tài khoản.
- AC-01.3 Given email đã tồn tại, When đăng ký lại, Then phản hồi **giống hệt** AC-01.1, không tạo tài khoản mới, chủ email nhận thư cảnh báo. *(Q1 đã chốt)*
- AC-01.5 Thời gian phản hồi của nhánh "email đã tồn tại" tương đương nhánh tạo mới (cả hai đều chạy bcrypt). *(cập nhật từ threat model, 2026-12-13)*
- AC-01.6 Given cùng một email bị đăng ký lặp lại nhiều lần trong 1 giờ, Then chủ email nhận tối đa 1 thư cảnh báo; phản hồi vẫn là 202. *(cập nhật từ threat model, 2026-12-13)*
- AC-01.4 Mật khẩu chỉ được lưu dạng băm bcrypt; không xuất hiện trong DB, log hay phản hồi.

**US-02 Xác minh email (M)** — *Là Khách vừa đăng ký, tôi muốn xác minh email để chứng minh email là của tôi.*
- AC-02.1 Given link còn hạn, When mở link, Then tài khoản chuyển `ACTIVE`.
- AC-02.2 Given link đã dùng hoặc quá 24 giờ, When mở link, Then trả 400 "liên kết không hợp lệ hoặc đã hết hạn".
- AC-02.3 When yêu cầu gửi lại email xác minh, Then các link cũ bị vô hiệu, link mới được gửi nếu tài khoản còn `UNVERIFIED`; phản hồi luôn là 202 dù email có tồn tại hay không.

**US-03 Đăng nhập (M)** — *Là Khách có tài khoản, tôi muốn đăng nhập bằng email và mật khẩu để dùng các chức năng của mình.*
- AC-03.1 Given tài khoản `ACTIVE`, When đăng nhập đúng, Then nhận access token (15 phút) và refresh token trong cookie không đọc được bằng JavaScript.
- AC-03.2 Given email không tồn tại, hoặc email tồn tại nhưng sai mật khẩu, When đăng nhập, Then cả hai trả 401 với **cùng thông báo** và thời gian phản hồi tương đương.
- AC-03.3 Given tài khoản `UNVERIFIED`, When đăng nhập đúng, Then đăng nhập được. *(Q2 đã chốt)*
- AC-03.4 Given tài khoản đang bị khoá (tạm hoặc bởi admin), When đăng nhập **đúng** mật khẩu, Then trả 423 (khoá tạm thì kèm thời điểm mở); When đăng nhập **sai** mật khẩu, Then trả 401 như thường và không tăng bộ đếm. *(cập nhật từ threat model, 2026-12-13)*

### E2. Phiên đăng nhập và token

**US-04 Duy trì đăng nhập (M)** — *Là Người dùng, tôi muốn được cấp access token mới khi token cũ hết hạn mà không phải nhập lại mật khẩu.*
- AC-04.1 Given refresh token R1 hợp lệ, When gọi refresh, Then nhận access token mới và refresh token R2; R1 không dùng được nữa.
- AC-04.2 Given refresh token hết hạn hoặc không tồn tại, When gọi refresh, Then trả 401 và cookie bị xoá.
- AC-04.3 Given tài khoản đang bị khoá, When gọi refresh, Then trả 401.
- AC-04.4 Given phiên đã quá 30 ngày kể từ lúc đăng nhập, When gọi refresh (kể cả refresh token còn hạn), Then trả 401; refresh token mới không bao giờ có hạn vượt quá hạn tuyệt đối của phiên. *(cập nhật từ threat model, 2026-12-13)*

**US-05 Chặn token bị đánh cắp (M)** — *Là Người dùng, tôi muốn nếu refresh token của tôi bị đánh cắp thì kẻ gian bị đẩy ra ngay khi hệ thống phát hiện.*
- AC-05.1 Given R1 đã được đổi thành R2, When ai đó gửi lại R1, Then trả 401, **R2 cũng bị thu hồi** (cả phiên), và sự kiện được ghi vào nhật ký bảo mật.

**US-06 Đăng xuất (M)** — *Là Người dùng, tôi muốn đăng xuất khỏi thiết bị này hoặc khỏi mọi thiết bị.*
- AC-06.1 When đăng xuất, Then phiên hiện tại bị thu hồi, cookie bị xoá.
- AC-06.2 Given 3 phiên đang mở, When đăng xuất mọi thiết bị, Then cả 3 refresh token đều trả 401.

**US-07 Quản lý phiên (S)** — *Là Người dùng, tôi muốn xem mình đang đăng nhập ở đâu và đá thiết bị lạ ra.*
- AC-07.1 When xem danh sách phiên, Then thấy mỗi phiên với thiết bị (user-agent), IP, lúc tạo, lần dùng cuối, và đánh dấu phiên hiện tại.
- AC-07.2 Given 2 phiên A và B, When ở A thu hồi B, Then B không refresh được, A vẫn dùng được.
- AC-07.3 When thu hồi phiên không thuộc về mình, Then trả 404.

**US-08 Xem thông tin tài khoản (M)** — *Là Người dùng, tôi muốn xem thông tin tài khoản của mình.*
- AC-08.1 Given access token hợp lệ, When xem thông tin, Then nhận id, email, vai trò, trạng thái xác minh, thời điểm tạo.
- AC-08.2 Given thiếu hoặc hết hạn access token, Then trả 401.

### E3. Mật khẩu

**US-09 Quên và đặt lại mật khẩu (M)** — *Là Khách quên mật khẩu, tôi muốn đặt lại qua email.*
- AC-09.1 Given một email tồn tại và một email không tồn tại, When yêu cầu đặt lại, Then cả hai trả 202; chỉ email tồn tại nhận link.
- AC-09.2 Given link còn hạn và 2 phiên đang mở, When đặt mật khẩu mới hợp lệ, Then mật khẩu cũ không đăng nhập được, mật khẩu mới thì được, cả 2 phiên cũ bị thu hồi, khoá tạm (nếu có) được gỡ, chủ tài khoản nhận email thông báo.
- AC-09.3 When dùng lại link đã dùng hoặc quá 30 phút, Then trả 400.

**US-10 Đổi mật khẩu (M)** — *Là Người dùng, tôi muốn đổi mật khẩu khi đang đăng nhập.*
- AC-10.1 Given 2 phiên A và B, When ở A đổi mật khẩu với mật khẩu hiện tại đúng, Then A vẫn dùng được, B bị thu hồi, chủ tài khoản nhận email thông báo.
- AC-10.2 Given mật khẩu hiện tại sai, Then trả 400, mật khẩu không đổi.

### E4. Chống tấn công

**US-11 Khoá tạm khi đoán mật khẩu (M)** — *Là Người dùng, tôi muốn tài khoản tự khoá khi có người đoán mật khẩu liên tục.*
- AC-11.1 Given tài khoản `ACTIVE`, When sai mật khẩu 5 lần liên tiếp, Then tài khoản bị khoá tạm và chủ tài khoản nhận email cảnh báo; lần thứ 6 nếu **đúng** mật khẩu thì trả 423, nếu sai thì trả 401. *(cập nhật từ threat model, 2026-12-13)*
- AC-11.2 Given đã qua 15 phút, When đăng nhập đúng, Then thành công và bộ đếm về 0.
- AC-11.3 Given sai 3 lần rồi đúng 1 lần, Then bộ đếm về 0.

**US-12 Giới hạn tần suất (M)** — *Là Người vận hành, tôi muốn chặn việc gửi request hàng loạt để bảo vệ người dùng và hệ thống.*
- AC-12.1 Given cùng một IP, When gọi đăng nhập 21 lần trong 1 phút, Then lần thứ 21 trả 429 kèm header `Retry-After`.
- AC-12.2 Áp dụng tương tự cho các giới hạn khác ở BR-06.
- AC-12.3 Given Redis không truy cập được, When gọi các endpoint có giới hạn, Then request vẫn được xử lý và có cảnh báo trong log. *(Q3 đã chốt)*

### E5. Quản trị

**US-13 Quản trị viên đầu tiên (M)** — *Là Người vận hành, tôi muốn có sẵn một tài khoản admin khi khởi động lần đầu.*
- AC-13.1 Given cấu hình có email/mật khẩu admin và email đó chưa tồn tại, When khởi động, Then tạo tài khoản `ADMIN`, `ACTIVE`.
- AC-13.2 Given không cấu hình hoặc email đã tồn tại, Then không làm gì.

**US-14 Xem và tìm người dùng (M)** — *Là Quản trị viên, tôi muốn xem danh sách người dùng để quản lý.*
- AC-14.1 When xem danh sách, Then nhận kết quả phân trang, lọc được theo email (chứa chuỗi), trạng thái, vai trò.
- AC-14.2 Given người gọi có vai trò `USER`, Then trả 403.

**US-15 Khoá / mở khoá người dùng (M)** — *Là Quản trị viên, tôi muốn khoá tài khoản vi phạm.*
- AC-15.1 Given người dùng X có phiên đang mở, When admin khoá X, Then X không refresh được (401) và không đăng nhập được (423).
- AC-15.2 When admin mở khoá X, Then X trở về `ACTIVE` hoặc `UNVERIFIED` tuỳ đã xác minh email hay chưa.
- AC-15.3 When admin tự khoá chính mình, Then trả 409.

**US-16 Đổi vai trò (M)** — *Là Quản trị viên, tôi muốn cấp hoặc gỡ quyền admin.*
- AC-16.1 When đổi vai trò của X, Then mọi phiên của X bị thu hồi để token mới mang vai trò mới.
- AC-16.2 When admin tự hạ vai trò của mình, Then trả 409 (luôn còn ít nhất một admin).

**US-17 Nhật ký bảo mật (S)** — *Là Quản trị viên, tôi muốn xem các sự kiện bảo mật để điều tra sự cố.*
- AC-17.1 Hệ thống ghi các sự kiện: đăng ký, đăng nhập thành công/thất bại, khoá/mở khoá, đặt lại/đổi mật khẩu, phát hiện dùng lại refresh token, đổi vai trò. Mỗi sự kiện có thời điểm, loại, người dùng (nếu có), IP, user-agent; không chứa mật khẩu hay token.
- AC-17.2 When admin xem nhật ký, Then nhận kết quả phân trang, lọc theo người dùng, loại sự kiện, khoảng thời gian.

### E6. Tích hợp và vận hành

**US-18 Dịch vụ khác tự kiểm token (M)** — *Là Dịch vụ khác, tôi muốn tự kiểm access token mà không phải gọi lại auth server mỗi request.*
- AC-18.1 Given một access token hợp lệ, When lấy khoá công khai từ endpoint JWKS, Then kiểm được chữ ký token bằng khoá có `kid` trùng với header token.
- AC-18.2 Given token có header `alg=none`, hoặc `alg=HS256` ký bằng khoá công khai, hoặc chữ ký bị sửa, When gọi API cần xác thực, Then trả 401. *(cập nhật từ threat model, 2026-12-13)*

**US-19 Chạy và thử bằng một lệnh (M)** — *Là Người vận hành (hoặc nhà tuyển dụng), tôi muốn chạy toàn bộ hệ thống bằng một lệnh và thử API trên trình duyệt.*
- AC-19.1 Given máy có Docker, When chạy một lệnh, Then trong 60 giây health check trả `UP` và trang Swagger mở được.
- AC-19.2 Email gửi ra khi chạy local được bắt lại và xem được trên web (không gửi ra ngoài).

**US-20 Pipeline bảo mật (M)** — *Là Tech Lead, tôi muốn mỗi pull request được tự động build, test và quét bảo mật để không lọt lỗi vào `main`.*
- AC-20.1 Mỗi PR chạy: build, test, lint, SAST, quét dependency, quét image (Trivy), quét secret (gitleaks).
- AC-20.2 Bất kỳ bước nào thất bại thì PR bị đánh dấu đỏ.

## 4. Yêu cầu phi chức năng

| Mã | Loại | Yêu cầu | Cách kiểm |
|---|---|---|---|
| NFR-01 | Bảo mật | Mật khẩu băm bcrypt cost 12; mọi token/mã dùng một lần chỉ lưu bản băm | Test + review |
| NFR-02 | Bảo mật | Không lộ email có tồn tại hay không ở đăng ký, đăng nhập, quên mật khẩu, gửi lại xác minh | AC-01.3, 02.3, 03.2, 09.1 |
| NFR-03 | Bảo mật | Không ghi log mật khẩu, token; email trong log được che (`n***@gmail.com`) | Test log + review |
| NFR-04 | Bảo mật | Mọi bí mật lấy từ biến môi trường; repo không chứa secret | gitleaks trong CI |
| NFR-05 | Bảo mật | Đáp ứng các mục liên quan của OWASP ASVS L1 chương V2 (xác thực), V3 (phiên) | Checklist ở bước 3 |
| NFR-06 | Bảo mật | Lỗi trả về không chứa stack trace hay thông tin nội bộ | Test |
| NFR-07 | Bảo mật | Giới hạn đã biết, ghi trong README: access token đã phát vẫn dùng được tới khi hết hạn (≤ 15 phút) sau khi bị khoá/đăng xuất | Tài liệu |
| NFR-08 | Hiệu năng | p95 < 150 ms cho endpoint không băm mật khẩu (refresh, thông tin tài khoản, danh sách admin, JWKS) | Đo bằng công cụ tải ở bước 5 |
| NFR-09 | Hiệu năng | p95 < 500 ms cho endpoint có bcrypt (đăng nhập, đăng ký, đổi mật khẩu) | Như trên |
| NFR-10 | Hiệu năng | Kiểm access token không cần truy vấn database | Thiết kế + test |
| NFR-11 | Sẵn sàng | Không giữ trạng thái trong bộ nhớ ứng dụng; chạy được nhiều instance song song | Thiết kế |
| NFR-12 | Sẵn sàng | Gửi email thất bại không làm hỏng request chính | Test |
| NFR-13 | Sẵn sàng | Thay đổi database qua migration có phiên bản; khởi động lại không mất dữ liệu | Test |
| NFR-14 | Bảo trì | Độ phủ test ≥ 80% dòng code tầng service; mỗi AC có ít nhất một test tự động | Báo cáo coverage trong CI |
| NFR-15 | Bảo trì | Test tích hợp chạy với PostgreSQL/Redis thật | CI |
| NFR-16 | Vận hành | Log có cấu trúc, mỗi request có mã truy vết (`requestId`) | Test |
| NFR-17 | Vận hành | Thời gian lưu và trả về theo UTC, định dạng ISO-8601 | Test |
| NFR-18 | Vận hành | Refresh token và link dùng một lần đã hết hạn quá 30 ngày được tự động dọn khỏi database | Test |
| NFR-19 | Bảo mật | Link trong email luôn dựng từ `FRONTEND_URL` cấu hình, không bao giờ từ header `Host` của request; mã nằm trong `#fragment` của link *(cập nhật từ threat model, 2026-12-13)* | Test với header Host giả |

## 5. Câu hỏi đã chốt (2026-12-13: chọn phương án (a) cho cả ba)

| # | Câu hỏi | Phương án | Đã chọn và lý do |
|---|---|---|---|
| Q1 | Đăng ký bằng email đã tồn tại thì trả gì? | (a) 202 giống đăng ký thành công + gửi thư cảnh báo cho chủ email · (b) 409 "email đã được dùng" | **(a)**: không lộ email nào đã đăng ký (NFR-02). Đổi lại, người dùng thật quên mình đã có tài khoản sẽ phải kiểm tra email. |
| Q2 | Tài khoản chưa xác minh email có được đăng nhập? | (a) Được, nhưng bị hạn chế (sau này: không bật được 2FA) · (b) Chặn đến khi xác minh | **(a)**: dễ demo và ít bỏ cuộc khi đăng ký. Đổi lại, email giả vẫn vào được hệ thống. |
| Q3 | Redis hỏng thì giới hạn tần suất xử lý ra sao? | (a) Cho qua (fail-open) + log cảnh báo · (b) Chặn hết (fail-closed) | **(a)**: Redis hỏng không kéo sập đăng nhập; vẫn còn khoá tài khoản (US-11) chặn đoán mật khẩu. Đổi lại, trong lúc hỏng thì mất lớp chặn theo IP. |

## 6. Danh sách Issue dự kiến

Tạo trên GitHub khi đã có repo. Mỗi issue một nhánh, một PR.

| Issue | Nội dung | Story |
|---|---|---|
| #1 | Đăng ký + băm mật khẩu + gửi email xác minh | US-01 |
| #2 | Xác minh email + gửi lại | US-02 |
| #3 | Đăng nhập + phát access/refresh token + JWKS | US-03, US-18 |
| #4 | Refresh xoay vòng + phát hiện dùng lại | US-04, US-05 |
| #5 | Đăng xuất, đăng xuất mọi nơi, thông tin tài khoản | US-06, US-08 |
| #6 | Quản lý phiên | US-07 |
| #7 | Quên / đặt lại / đổi mật khẩu | US-09, US-10 |
| #8 | Khoá tạm + giới hạn tần suất | US-11, US-12 |
| #9 | Vai trò, admin đầu tiên, API quản trị | US-13 → US-16 |
| #10 | Nhật ký bảo mật | US-17 |
| #11 | Docker Compose, Swagger, health check, bắt email local | US-19 *(Sprint 0)* |
| #12 | CI: build, test, lint, SAST, quét dependency, Trivy, gitleaks | US-20 *(Sprint 0)* |
