# Kiến trúc microservice

| Dự án | Cổng | Việc làm | Schema |
|---|---|---|---|
| `discovery-server` | 8761 | Eureka | |
| `config-server` | 8888 | Phát cấu hình từ `config-repo/` | |
| `api-gateway` | 8080 | Cửa vào duy nhất, chứa giao diện web | |
| `auth-service` | 5011 | Đăng ký, đăng nhập, người dùng | `auth` |
| `court-service` | 5012 | Sân, loại sân, địa chỉ, khung giờ, lịch, giá, ảnh | `court` |
| `booking-service` | 5013 | Đặt sân, chỗ trống, thanh toán VNPay, đánh giá, thống kê | `booking` |

## Chạy
```
.\start-all.ps1 -Build
.\stop-all.ps1
```
Mở http://localhost:8080. Eureka: http://localhost:8761. Log trong `logs/`. Sửa code xong phải dừng rồi chạy lại với `-Build`.

Bí mật (`DB_PASSWORD`, `JWT_SECRET`, khóa VNPay) nằm trong `.env` ở thư mục gốc, không commit và không ghi vào `config-repo`.

## Chạy trong IntelliJ
Chạy `.\stop-all.ps1` trước để khỏi trùng cổng. Trong tab Services, chạy theo thứ tự, đợi dòng `Started ...` rồi mới chạy tiếp:

1. `DiscoveryServerApplication`
2. `ConfigServerApplication`
3. `AuthServiceApplication`, `CourtServiceApplication`, `BookingServiceApplication`
4. `ApiGatewayApplication`

Mở http://localhost:8080 (đợi khoảng 30 giây để Gateway nhận các service). `BackendSpringApplication` là bản monolith, không cần chạy.

## Service gọi nhau (OpenFeign, đường dẫn `/internal/**`)
| Từ | Đến | Để làm gì |
|---|---|---|
| booking | court | Thông tin sân, khung giờ kèm giá và lịch, sân của một chủ sân |
| booking | auth | Tên, email khách |
| court | booking | Điểm đánh giá, kiểm tra khung giờ đã có đơn, xóa dữ liệu khi xóa sân |

`/internal/**` không đi qua Gateway; các service chỉ nghe trên `127.0.0.1`.

## Khi một service tắt
- Dữ liệu chỉ để hiển thị (tên, điểm đánh giá) được bỏ trống, trang vẫn dùng được.
- Thao tác cần kiểm tra quyền hoặc ghi dữ liệu trả 503.
- Đường dẫn thuộc chính service đang tắt: Gateway trả 500.

## Khác với bản monolith
- Không còn khóa ngoại giữa các service. Xóa sân gọi `booking-service` xóa đơn trước khi hoàn tất; đây không phải giao dịch phân tán thật, nếu lỗi đúng lúc commit thì đơn đã xóa mà sân còn.
- Chống đặt quá số sân bằng `pg_advisory_xact_lock(courtId)` thay cho khóa dòng sân.
- Bảng `bookings` lưu thêm giờ bắt đầu, giờ kết thúc.
- Ba service dùng chung một tài khoản database.

## Dữ liệu
`node migration/split-schemas.js` chép từ schema `public` (monolith) sang ba schema mới, chỉ chạy được khi các bảng đích trống; `--verify` chỉ so sánh. Chép ngày 25/12/2026. Từ đó hai bên **không đồng bộ**: dữ liệu tạo ở cổng 8080 không xuất hiện ở bản monolith và ngược lại.

`backend-spring/` (monolith) và `backend/` (Node) được giữ để đối chiếu.

## File SQL
`database/sport_booking.sql` tạo cả ba schema (kèm loại sân và khung giờ mẫu) trên database trống:
```
createdb -U postgres -E UTF8 thethao1
psql -U postgres -d thethao1 -v ON_ERROR_STOP=1 -f database/sport_booking.sql
```
Bản MySQL cũ (cho bản Node) nằm trong `database/mysql/`. Muốn sao lưu cả dữ liệu thì dùng `pg_dump`.

## Đã thử (25/12/2026)
24/24 bước trên Chrome; 80 request công khai cho kết quả giống monolith; 10 lượt đặt đồng thời với 2 sân ra đúng 2 đơn; xóa sân xóa đơn bên `booking-service`; tắt `booking-service` thì tìm sân vẫn chạy.

## Chưa làm
Thanh toán VNPay thật, fallback ở Gateway, xác thực giữa các service, tracing, Docker.
