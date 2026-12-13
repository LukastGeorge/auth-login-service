# 0005. Lưu trữ: PostgreSQL + Flyway cho dữ liệu, Redis cho giới hạn tần suất

- Trạng thái: **Đã chấp nhận** (Trường, 2026-12-13)
- Ngày: 2026-12-13
- Liên quan: US-12, NFR-11, NFR-13, Q3 (đã chốt fail-open)

## Bối cảnh

Cần lưu người dùng, refresh token, link dùng một lần, nhật ký bảo mật (cần ràng buộc, transaction, khoá dòng).
Cần đếm số request theo IP/email trong cửa sổ thời gian, dùng chung giữa nhiều instance (NFR-11).

## Các phương án đã cân nhắc

**Dữ liệu chính**

| Phương án | Ưu | Nhược |
|---|---|---|
| **A. PostgreSQL** | Transaction, `FOR UPDATE`, kiểu `UUID`/`INET`/`JSONB`; phổ biến trong doanh nghiệp | — |
| B. MySQL | Phổ biến | Ít kiểu dữ liệu tiện như `INET`, `JSONB` |
| C. MongoDB | Linh hoạt | Dữ liệu ở đây có quan hệ rõ ràng, cần transaction → không hợp |

Thay đổi schema: **Flyway** (migration SQL thuần, dễ đọc, dễ review) thay vì Liquibase (XML/YAML, mạnh hơn nhưng không cần)
và thay vì `ddl-auto=update` (bị cấm ngoài dev theo quy tắc dự án).

**Đếm giới hạn tần suất**

| Phương án | Ưu | Nhược |
|---|---|---|
| A. Đếm trong bộ nhớ ứng dụng | Không cần thêm dịch vụ | Mỗi instance đếm riêng → vi phạm NFR-11 |
| B. Đếm trong PostgreSQL | Không cần thêm dịch vụ | Ghi DB mỗi request đăng nhập; DB thành điểm nghẽn |
| **C. Redis** (`INCR` + `EXPIRE`, cửa sổ cố định) | Nhanh, có TTL sẵn, dùng chung giữa các instance | Thêm một dịch vụ phải vận hành |

## Quyết định

PostgreSQL + Flyway; Redis chỉ dùng cho giới hạn tần suất, không lưu dữ liệu quan trọng.
Redis hỏng → cho qua và ghi cảnh báo (Q3 đã chốt). Dùng bản ổn định mới nhất của cả hai; số phiên bản cụ thể
của image Docker sẽ được ghim ở Sprint 0 (không dùng tag `latest`, để build lặp lại được và Trivy quét đúng image).
Ghi chú: Redis đã đổi giấy phép từ bản 7.4; nếu điều đó thành vấn đề thì **Valkey** (bản fork giấy phép BSD,
tương thích giao thức) thay vào được mà không đổi code.

## Hệ quả

- Tốt: dữ liệu nhất quán; Redis mất dữ liệu cũng không sao (chỉ là bộ đếm).
- Xấu: thêm Redis vào hạ tầng → `docker compose` có thêm một dịch vụ.
- Rủi ro: cửa sổ cố định cho phép dồn request ở ranh giới hai cửa sổ (tối đa gấp đôi giới hạn trong thời gian ngắn).
  Chấp nhận cho v0.1 vì đã có khoá tài khoản (US-11) làm lớp bảo vệ thứ hai.
