# Dự án sport_booking: tổng quan và nhật ký chuyển đổi

Cập nhật: 25/12/2026. Nhánh: `lvDung2704`.

## 0. Đọc trước

**Dự án:** website đặt sân thể thao (SportHub). Ba vai trò: khách hàng (`KhachHang`) tìm sân, đặt sân, thanh toán, đánh giá; chủ sân (`ChuSan`) quản lý sân, lịch, giá, đơn đặt, thống kê; quản trị (`Admin`). Thanh toán tại sân hoặc cọc online 30% qua VNPay.

**Đang có 3 bản backend:**

| Bản | Thư mục | Mở ở | Dữ liệu |
|---|---|---|---|
| Microservice (mới nhất) | `api-gateway/`, `auth-service/`, `court-service/`, `booking-service/`, `discovery-server/`, `config-server/` | http://localhost:8080 | PostgreSQL, schema `auth`, `court`, `booking` |
| Monolith Spring Boot | `backend-spring/` | http://localhost:5001 | PostgreSQL, schema `public` |
| Node (gốc) | `backend/` + `frontend/` | http://localhost:5000/frontend/index.html | MySQL |

Ba bản **không đồng bộ dữ liệu** với nhau.

**Mã nguồn:** ngày 25/12/2026 đã commit toàn bộ trên nhánh `lvDung2704` và đẩy lên https://github.com/lvDung274/Sport_booking (nhánh `main`, remote `lvdung274`, repo công khai). Remote `origin` vẫn là `namkai29/sport_booking`, không đẩy vào đó.

**Đề cương:** file `.docx` ở thư mục gốc, đã sửa theo nhận xét ngày 25/12/2026. Bảng quy tắc R01–R13 trong đề cương là danh sách việc cần cài đặt; R07–R11, R13 **chưa làm xong trong mã**. R01, R02, R04 đã sửa trong bản microservice ngày 25/12/2026, có test (`gradlew test` ở `booking-service`, `court-service`), đã commit và cập nhật bảng trạng thái trong đề cương. Giữ lại `backend/` và `frontend/`.

**Tài liệu khác:** [microservices.md](microservices.md) (cách chạy và giới hạn của bản microservice), [api-checklist.md](api-checklist.md) (41 API và bảng đổi tên field).

## 1. Mục tiêu và quyết định đã chốt

Chuyển backend Node.js/Express + MySQL sang Spring Boot + PostgreSQL mà không sót chức năng.

| Hạng mục | Lựa chọn |
|---|---|
| Java | JDK 26 |
| Build | Gradle |
| Truy cập dữ liệu | Spring Data JPA (ánh xạ entity) |
| Database | PostgreSQL, database `thethao1` |
| Đổi bảng | Flyway |
| Đặt tên | Code, bảng, cột, field JSON, đường dẫn API đều bằng tiếng Anh; API dạng `/api/v1/...` |
| Giữ nguyên | Giá trị dữ liệu (`KhachHang`, `ChuSan`, `cho_xac_nhan`...) và thông báo lỗi tiếng Việt |
| Bảo mật | Sửa lỗi bảo mật ngay trong lúc chuyển |
| Bản gốc | `backend/` và `frontend/` giữ nguyên để đối chiếu |

## 2. Cấu trúc liên quan

| Thư mục | Nội dung |
|---|---|
| `backend/` | Bản Node cũ (cổng 5000) |
| `frontend/` | Giao diện cũ, dùng cho bản Node |
| `backend-spring/` | Bản Spring Boot (cổng 5001) |
| `backend-spring/src/main/resources/static/` | Bản sao giao diện đã sửa cho Spring Boot |
| `backend-spring/src/main/resources/db/migration/` | Flyway `V1` (tạo bảng), `V2` (đổi tên sang tiếng Anh) |
| `migration/` | Script chép dữ liệu MySQL sang PostgreSQL |
| `docs/api-checklist.md` | Danh sách 41 API cũ và mới, bảng đổi tên field |
| `config-repo/` | Cấu hình chung cho các service (không chứa mật khẩu) |
| `database/sport_booking.sql` | Tạo 3 schema PostgreSQL; bản MySQL cũ ở `database/mysql/` |
| `start-all.ps1`, `stop-all.ps1` | Bật, tắt bản microservice |

## 3. Các bước đã làm

### Bước 1: Lập checklist API
Liệt kê toàn bộ API của bản Node vào `docs/api-checklist.md`, đánh dấu từng API khi làm xong để không sót.

### Bước 2: Tạo dự án và database
Tạo `backend-spring`, tạo database PostgreSQL, viết `V1__init_schema.sql`.

### Bước 3: Chép dữ liệu
Chép toàn bộ 10 bảng từ MySQL sang PostgreSQL và so từng giá trị.

| Bảng | Số dòng |
|---|---|
| court_types | 8 |
| users | 13 |
| addresses | 15 |
| courts | 13 |
| time_slots | 7 |
| court_prices | 32 |
| court_schedules | 28 |
| bookings | 4 |
| payments | 4 |
| reviews | 0 |

### Bước 4: Đổi tên sang tiếng Anh
Thêm `V2__rename_to_english.sql`, cập nhật script chép dữ liệu và checklist theo tên mới. Dữ liệu giữ nguyên.

### Bước 5: Viết backend
Viết 10 entity, 10 repository, service, controller, JWT, phân quyền và xử lý lỗi. Làm Auth (4 API) trước, sau đó 37 API còn lại. Chép 24 ảnh sân sang `backend-spring/uploads/courts`.

Đã sửa thêm:
- Đăng ký không còn cho client tự chọn `role`.
- VNPay đối chiếu số tiền trả về với tiền cọc.
- Hủy đơn không xóa trạng thái đã thanh toán của khoản đã nhận.

Danh sách đầy đủ các điểm khác bản Node nằm trong `docs/api-checklist.md`.

### Bước 6: So sánh với bản Node
- Auth: 22/22 đạt.
- Sân: 31/31 đạt.
- Toàn bộ module: 171/171 đạt, gồm thử đặt đồng thời (không đặt quá số sân) và chữ ký VNPay.

### Bước 7: Commit backend
Commit `9d22301` "Add Spring Boot backend with PostgreSQL".

### Bước 8: Chuyển giao diện
- Chép `frontend/` vào `static/`, đổi đường dẫn API và tên field.
- Mở quyền xem trang, CSS, JS trong `SecurityConfig`.
- Đổi đường dẫn trang kết quả VNPay thành `/payment-result.html`.
- Thử trên Chrome: 24/24 bước đạt (đăng ký, đăng nhập, quản lý sân, lịch, giá, đặt sân, hủy, xác nhận, thống kê, đánh giá). Nút "Xác nhận đặt sân" được kích hoạt bằng lệnh, cần bấm tay để kiểm tra lại.

### Bước 9: Cấu hình IntelliJ
Thêm `README.md`, file `.env` và cấu hình chạy **Sport Booking (bootRun)** trong `.idea/runConfigurations` (ở cả thư mục gốc và `backend-spring`, chỉ lưu trên máy này). Thư mục gốc đã liên kết `backend-spring` làm dự án Gradle (`.idea/gradle.xml`).

### Bước 10: Eureka, Config Server, Gateway (25/12/2026)
Thêm `discovery-server` (8761), `config-server` (8888, đọc thư mục `config-repo`), `api-gateway` (8080). `backend-spring` đăng ký vào Eureka và lấy cấu hình từ Config Server. Spring Cloud 2026.0.1. Thử qua Gateway: 24/24 bước đạt. Backend **chưa tách** thành nhiều service.

Chạy tất cả bằng jar (tắt server đang giữ cổng 5001 trước):
```
.\start-all.ps1 -Build
.\stop-all.ps1
```
Ứng dụng: http://localhost:8080, Eureka: http://localhost:8761. Log nằm trong `logs/`. Không ghi mật khẩu vào `config-repo`.

### Bước 11: Tách microservice (25/12/2026)
Tách thành `auth-service`, `court-service`, `booking-service`, mỗi service một schema, gọi nhau bằng OpenFeign. Cách chạy và chi tiết: [microservices.md](microservices.md). Mục 4 dưới đây là cách chạy bản monolith.

## 4. Cách chạy lại bản monolith

Bản microservice: chạy `.\start-all.ps1 -Build`, xem [microservices.md](microservices.md).

### Chạy ứng dụng trên IntelliJ
1. Mở thư mục `backend-spring`, chọn **Trust Project**.
2. Đặt Gradle JVM và Project SDK là JDK 26.
3. Chạy **Sport Booking (bootRun)**, mở http://localhost:5001

PostgreSQL phải đang chạy. Bản này vẫn chạy được khi Config Server tắt. Cấu hình nằm trong `backend-spring/.env` (mẫu ở `.env.example`, không commit file `.env`).

### Dựng lại database từ đầu (máy mới hoặc database trống)
1. Sao chép `migration/.env.example` thành `migration/.env`, điền mật khẩu PostgreSQL. Thông tin MySQL lấy từ `backend/.env`.
2. Tạo database:
   ```
   cd migration
   npm install
   node create-database.js
   ```
3. Chạy ứng dụng Spring một lần để Flyway tạo bảng.
4. Chép và kiểm tra dữ liệu:
   ```
   node migrate-data.js
   node migrate-data.js --verify
   ```

Script chỉ đọc MySQL và từ chối chép nếu bảng PostgreSQL đã có dữ liệu.

## 5. Việc còn lại
- [x] Commit và đẩy giao diện, microservice, tài liệu (25/12/2026).
- [ ] Cài đặt các quy tắc còn thiếu trong đề cương (chờ đồng ý trước khi sửa mã).
- [ ] Dọn cấu hình mẫu của bản Node cũ trước khi nộp.
- [ ] `README.md` ở thư mục gốc mới chỉ hướng dẫn bản Node.
- [ ] Chưa làm cho microservice: fallback ở Gateway, xác thực giữa các service, tracing, Docker.
- [x] Chạy được trong IntelliJ từ cửa sổ thư mục gốc (25/12/2026).
- [ ] Thử thanh toán thật với VNPay sandbox, đăng ký lại URL IPN.
- [ ] Chép lại dữ liệu từ MySQL ngay trước khi chuyển hẳn. Cần làm trống các bảng PostgreSQL trước, và chép cả ảnh mới trong `backend/uploads/courts`.
- [ ] Form đăng ký có ô số điện thoại nhưng không gửi lên server.

## 6. Lỗi giao diện đã thấy, chưa sửa
- Khi sửa sân, quận và phường có thể không tự điền nếu API tỉnh thành phản hồi chậm.
- Ở tab lịch và giá, chọn sân ngay khi vừa mở tab có thể bị xóa lựa chọn do danh sách tải lại.
- Từ 0h đến 7h, ngày đặt mặc định là ngày hôm trước (tính theo UTC).
- Trang chủ sân luôn hiện "Xin chào, Admin".

## 7. Nguyên tắc làm việc
Hỏi xác nhận trước khi thực hiện một task. Không tự làm khi chưa chắc chắn hoặc thiếu ngữ cảnh.
