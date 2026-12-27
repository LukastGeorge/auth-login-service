# Runbook

Việc cần làm khi vận hành. Lệnh viết cho `docker compose`, chạy trong Git Bash hoặc Linux, tại thư mục dự án.

## 1. Thay khoá ký JWT

Access token được ký bằng khoá riêng `JWT_PRIVATE_KEY`. Dịch vụ khác kiểm chữ ký bằng khoá công khai lấy ở
`/.well-known/jwks.json` và được lưu tạm 5 phút. `kid` tự tính từ khoá nên không phải đặt tay.

### 1.1 Thay định kỳ, không ai bị gián đoạn

Tạo cặp khoá mới ở ngoài thư mục dự án:

```bash
openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 -out ~/jwt-new.pem
openssl pkey -in ~/jwt-new.pem -pubout -out ~/jwt-new.pub.pem
openssl pkey -in ~/jwt-old.pem -pubout -out ~/jwt-old.pub.pem
```

| Bước | `JWT_PRIVATE_KEY` | `JWT_PREVIOUS_PUBLIC_KEYS` | Sau đó chờ |
|---|---|---|---|
| 1. Công bố trước khoá mới | khoá riêng **cũ** | khoá công khai **mới** | 5 phút, để dịch vụ khác tải lại JWKS |
| 2. Ký bằng khoá mới | khoá riêng **mới** | khoá công khai **cũ** | 16 phút, để token ký bằng khoá cũ hết hạn |
| 3. Bỏ khoá cũ | khoá riêng **mới** | để trống | xong |

Giá trị trong `.env` có dạng `base64:<PEM mã hoá base64>`:

```bash
echo "base64:$(base64 -w0 < ~/jwt-new.pem)"      # cho JWT_PRIVATE_KEY
echo "base64:$(base64 -w0 < ~/jwt-old.pub.pem)"  # cho JWT_PREVIOUS_PUBLIC_KEYS
docker compose up -d app                         # chạy lại sau mỗi bước
curl -s http://localhost:8080/.well-known/jwks.json   # bước 1 và 2: 2 khoá; bước 3: 1 khoá
```

Quên tiền tố `base64:` thì ứng dụng không khởi động và báo lỗi, nhưng không in khoá ra log.

### 1.2 Khoá riêng bị lộ

Người có khoá riêng tự tạo được access token ADMIN. Làm ngay, chấp nhận gián đoạn:

1. Đặt `JWT_PRIVATE_KEY` là khoá mới và để trống `JWT_PREVIOUS_PUBLIC_KEYS`. **Không** giữ khoá công khai cũ.
2. `docker compose up -d app`. Mọi access token cũ bị từ chối ngay ở dịch vụ này; client tự gọi `/refresh` để lấy
   token mới, người dùng không phải đăng nhập lại.
3. Báo các dịch vụ khác tải lại JWKS. Nơi nào còn lưu tạm thì vẫn tin khoá cũ thêm tối đa 5 phút.
4. Xem nhật ký bảo mật từ lúc nghi bị lộ, nhất là `ROLE_CHANGED`, `ACCOUNT_ADMIN_LOCKED`, `ACCOUNT_UNLOCKED`.

## 2. Nghi có tấn công dò mật khẩu

```sql
-- IP có nhiều lần đăng nhập sai nhất trong một giờ qua
SELECT ip, count(*) AS so_lan, count(DISTINCT user_id) AS so_tai_khoan
FROM audit_logs
WHERE event_type = 'LOGIN_FAILED' AND created_at > now() - interval '1 hour'
GROUP BY ip ORDER BY so_lan DESC LIMIT 20;
```

Một IP thử nhiều tài khoản là dấu hiệu dò mật khẩu. Chặn IP đó ở tường lửa hoặc reverse proxy. Muốn siết giới hạn
thì sửa `app.rate-limit.rules` trong `application.yml`.

`REFRESH_TOKEN_REUSE` nghĩa là một refresh token đã đổi rồi còn được gửi lại; phiên đó đã tự bị thu hồi. Có thể do
hai tab cùng làm mới một lúc, nên chỉ đáng lo khi IP hoặc user-agent khác hẳn lần đăng nhập.

## 3. Redis hỏng

Đăng nhập vẫn chạy và health check vẫn `UP`. Trong lúc đó **không có giới hạn tần suất**; khoá tạm sau 5 lần sai vẫn
hoạt động vì nằm trong PostgreSQL. Log có cảnh báo từ `RateLimitService`. Khởi động lại Redis là đủ; mất dữ liệu Redis
không sao vì chỉ có bộ đếm ngắn hạn.

## 4. Email không gửi được

Request của người dùng vẫn thành công, log có lỗi từ `MailDispatcher`. Email lỗi không tự gửi lại. Sau khi SMTP chạy
lại, người dùng bấm "gửi lại email xác minh" hoặc "quên mật khẩu".

## 5. Admin quên mật khẩu

Dùng luồng quên mật khẩu như mọi người. Đổi `ADMIN_PASSWORD` rồi khởi động lại **không** có tác dụng: biến này chỉ
dùng khi email đó chưa có tài khoản.
