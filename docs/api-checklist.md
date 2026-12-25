# Checklist chuyển backend Node.js sang Spring Boot

Hành vi chuẩn: thư mục `backend/`. Bản Spring dùng đường dẫn và tên field **tiếng Anh**. Đánh dấu `[x]` khi API đã viết xong **và** đã so sánh với bản Node.

Quyền: **Mở** = không cần đăng nhập, **Login** = có token, **OWNER** = role `ChuSan`, **ADMIN** = role `Admin`.

## Quy ước chung

- [x] Lỗi trả về `{ "message": "..." }`, thông báo giữ tiếng Việt.
- [x] Thiếu header `Authorization`: 401 `Chưa đăng nhập`. Token sai hoặc hết hạn: 401 `Token không hợp lệ`. Sai role: 403 `Không có quyền truy cập`.
- [x] JWT HS256, claim `id` và `role`, hạn 1 ngày, secret từ 32 byte.
- [x] Mật khẩu bcrypt cost 10; hash do bản Node tạo vẫn đăng nhập được.
- [x] CORS mở cho mọi origin.
- [x] Múi giờ ứng dụng `Asia/Ho_Chi_Minh`.
- [x] Mỗi API công khai mới phải thêm vào `SecurityConfig` (mặc định yêu cầu đăng nhập).
- [x] Phục vụ ảnh tại `/uploads/courts/**` (cache 7 ngày, `immutable`).
- [x] Phục vụ giao diện tại `/` (bản sao trong `backend-spring/src/main/resources/static/`).
- [x] Số `DECIMAL` (`price`, `totalPrice`, `amount`, `latitude`, `longitude`) trả dạng **chuỗi** (`"150000.00"`) như bản Node.
- [x] Giờ dạng `HH:mm:ss`, ngày dạng `yyyy-MM-dd`.
- [x] Cập nhật bản sao giao diện theo đường dẫn và tên field mới; `frontend/` gốc giữ nguyên cho bản Node.

## Bảng đổi tên field

Giá trị giữ nguyên (`KhachHang`, `ChuSan`, `Nam`, `Mo`, `cho_xac_nhan`, `vnpay`...).

| Cũ | Mới | Cũ | Mới |
|---|---|---|---|
| `ten` (người dùng) | `name` | `matKhau` | `password` |
| `gioiTinh` | `gender` | `tenLoai` | `courtTypeName` |
| `nguoiDungId` | `userId` | `chuSanId` | `ownerId` |
| `sanId` | `courtId` | `loaiSanId` | `courtTypeId` |
| `diaChiId` | `addressId` | `tenSan` | `courtName` |
| `moTa` | `description` | `hinhAnh` / `hinhAnhFile` | `imageUrl` / `image` |
| `soLuongSan` | `courtQuantity` | `tinhTrang` | `courtStatus` |
| `ngayTaoSan` | `createdAt` | `tinhThanh` | `province` |
| `quanHuyen` | `district` | `phuongXa` | `ward` |
| `diaChiChiTiet` | `street` | `viDo` / `kinhDo` | `latitude` / `longitude` |
| `khungGioId` | `timeSlotId` | `gioBatDau` / `gioKetThuc` | `startTime` / `endTime` |
| `giaSanId` | `priceId` | `thuTrongTuan` | `dayOfWeek` |
| `gia` | `price` | `lichSanId` | `scheduleId` |
| `ngay` | `date` | `trangThai` | `status` |
| `datSanId` | `bookingId` | `ngayDat` | `bookingDate` |
| `soLuong` | `quantity` | `tongTien` | `totalPrice` |
| `phuongThuc(ThanhToan)` | `paymentMethod` | `trangThaiTT` | `paymentStatus` |
| `soTien` | `amount` | `maGiaoDich` | `transactionCode` |
| `ngayTT` | `paidAt` | `tienCoc` | `depositAmount` |
| `conLaiTaiSan` | `remainingAmount` | `danhGiaId` | `reviewId` |
| `soSao` | `rating` | `noiDung` | `comment` |
| `ngayDG` | `createdAt` | `tenKhach` / `emailKhach` | `customerName` / `customerEmail` |
| `tongDanhGia` | `reviewCount` | `diemTrungBinh` | `averageRating` |
| `daDat` / `conLai` | `bookedCount` / `availableCount` | `sucChua` | `capacity` |
| `lichChuSan` | `scheduleStatus` | `tuDongXacNhan` | `autoConfirmed` |

## 1. Auth (4)

| ✓ | API mới | API cũ | Quyền | Request → kết quả |
|---|---|---|---|---|
| [x] | `POST /api/v1/auth/register` | `/api/auth/register` | Mở | `name, email, password, gender` → `Đăng ký thành công` |
| [x] | `POST /api/v1/auth/login` | `/api/auth/login` | Mở | `email, password` → `{message, token, user:{id, name, role}}` |
| [x] | `GET /api/v1/auth/me` | `/api/auth/me` | Login | `{id, role, iat, exp}` |
| [x] | `GET /api/v1/auth/admin` | `/api/auth/admin` | ADMIN | `{message:"Hello Admin"}` |

Lỗi: `Vui lòng chọn giới tính hợp lệ`, `Email đã tồn tại`, `Email không tồn tại`, `Sai mật khẩu`.

Khác bản Node (có chủ đích):

- `register` bỏ qua `role`, luôn tạo `KhachHang`.
- Thiếu trường: 400 `Vui lòng nhập đầy đủ thông tin`; tên, email quá 100 ký tự hoặc mật khẩu quá 72 byte: 400 `Thông tin đăng ký quá dài`.
- Lỗi hệ thống trả `Lỗi hệ thống`, không trả chi tiết lỗi database.

## 2. Sân (5)

| ✓ | API mới | API cũ | Quyền | Kết quả và lỗi |
|---|---|---|---|---|
| [x] | `POST /api/v1/courts` (multipart) | `POST /api/san` | OWNER | **200** `{message:"Tạo sân thành công", courtId}`; `Loại sân không hợp lệ`, `Sân đã tồn tại` |
| [x] | `GET /api/v1/courts` | `GET /api/san` | OWNER | Sân của mình, kèm loại sân và địa chỉ |
| [x] | `GET /api/v1/courts/{id}` | `GET /api/san/:id` | Login | 404 `Không tìm thấy sân` |
| [x] | `PUT /api/v1/courts/{id}` (multipart) | `PUT /api/san/:id` | OWNER | `Cập nhật thành công`; 404 `Không tồn tại`; 403 `Không có quyền` |
| [x] | `DELETE /api/v1/courts/{id}` | `DELETE /api/san/:id` | OWNER | `Xóa thành công`; 404; 403 |

- [x] Trùng sân = cùng chủ, cùng tên và cùng 4 trường địa chỉ.
- [x] `courtQuantity` tối thiểu 1.
- [x] Ảnh tối đa 5MB (`Ảnh sân không được vượt quá 5MB`), chỉ JPG/PNG/WebP/GIF, kiểm tra byte đầu file (`File tải lên không phải ảnh hợp lệ`), đuôi file theo nội dung thật, tên `<millis>-<uuid>.<ext>`.
- [x] Sửa không gửi ảnh thì giữ ảnh cũ; đổi ảnh hoặc xóa sân thì xóa file cũ; lỗi giữa chừng thì xóa file vừa upload.
- [x] Tạo và sửa sân + địa chỉ trong một transaction. Xóa sân không xóa địa chỉ.
- [x] Chép ảnh từ `backend/uploads/courts`.

Khác bản Node (có chủ đích): thiếu tên sân, tên quá dài hoặc tọa độ sai trả 400 (`Vui lòng nhập tên sân`, `Thông tin sân quá dài`, `Tọa độ không hợp lệ`) thay vì lỗi 500.

## 3. Khung giờ và lịch (9)

| ✓ | API mới | API cũ | Quyền |
|---|---|---|---|
| [x] | `GET /api/v1/time-slots?courtId=` | `GET /api/lich-san/ds-khung-gio` | Mở |
| [x] | `GET /api/v1/courts/{courtId}/time-slots` | `GET /api/lich-san/khung-gio/:sanId` | Mở |
| [x] | `POST /api/v1/courts/{courtId}/time-slots` | `POST /api/lich-san/khung-gio/:sanId` | OWNER |
| [x] | `POST /api/v1/courts/{courtId}/time-slots/copy-default` | `.../copy-default` | OWNER |
| [x] | `DELETE /api/v1/courts/{courtId}/time-slots/{timeSlotId}` | `DELETE /api/lich-san/khung-gio/:sanId/:khungGioId` | OWNER |
| [x] | `POST /api/v1/schedules/bulk` | `POST /api/lich-san/bulk` | OWNER |
| [x] | `GET /api/v1/courts/{courtId}/schedules` | `GET /api/lich-san/:sanId` | Mở |
| [x] | `PUT /api/v1/schedules/{id}` | `PUT /api/lich-san/:id` | OWNER |
| [x] | `DELETE /api/v1/schedules/{id}` | `DELETE /api/lich-san/:id` | OWNER |

- [x] Không có `courtId` thì trả khung mẫu; sân chưa có khung riêng cũng dùng khung mẫu.
- [x] Thêm khung: 201; `Vui lòng nhập giờ bắt đầu và kết thúc`, `Giờ kết thúc phải sau giờ bắt đầu`, `Khung giờ này đã tồn tại`.
- [x] Sao chép mẫu: sân đã có khung riêng thì `count=0`, `Sân đã có khung giờ riêng`.
- [x] `bulk` **xóa toàn bộ lịch của sân trong ngày** rồi chèn lại; trả `successCount, failCount, success, failed[reason]`. Kiểm tra từng dòng trước khi ghi.
- [x] `status` chỉ `Mo`, `Dong`, `BaoTri` (`Sai trạng thái`, `Thiếu dữ liệu`).

## 4. Giá (5)

| ✓ | API mới | API cũ | Quyền |
|---|---|---|---|
| [x] | `POST /api/v1/prices/bulk` | `POST /api/gia-san/bulk` | OWNER |
| [x] | `GET /api/v1/courts/{courtId}/prices` | `GET /api/gia-san/:sanId` | Mở |
| [x] | `PUT /api/v1/prices/{id}` | `PUT /api/gia-san/:id` | OWNER |
| [x] | `DELETE /api/v1/prices/{id}` | `DELETE /api/gia-san/:id` | OWNER |
| [x] | `DELETE /api/v1/courts/{courtId}/time-slots/{timeSlotId}/prices` | `DELETE /api/gia-san/san/:sanId/khung-gio/:khungGioId` | OWNER |

- [x] `dayOfWeek` 2–8 (8 = Chủ nhật), `price > 0` (`Giá không hợp lệ`, `Dữ liệu không hợp lệ`).
- [x] Trong `bulk`, thứ 7 và 8 có giá `round(price * 1.2)`; `PUT` không nhân. Bản Node chỉ nhân khi thứ được gửi dạng số.
- [x] `bulk` cập nhật nếu đã có (sân, khung, thứ), chưa có thì chèn.

## 5. Đặt sân (9)

| ✓ | API mới | API cũ | Quyền |
|---|---|---|---|
| [x] | `GET /api/v1/courts/search?courtTypeId=&province=&courtName=` | `GET /api/bookings/search` | Mở |
| [x] | `GET /api/v1/courts/{courtId}/availability?date=` | `GET /api/bookings/check-available` | Mở |
| [x] | `GET /api/v1/courts/{id}/details` | `GET /api/bookings/detail/:id` | Mở |
| [x] | `POST /api/v1/bookings` | `POST /api/bookings` | Login |
| [x] | `GET /api/v1/bookings/me` | `GET /api/bookings/my-history` | Login |
| [x] | `PUT /api/v1/bookings/{id}/cancel` | `PUT /api/bookings/cancel/:id` | Login |
| [x] | `GET /api/v1/owner/bookings` | `GET /api/bookings/owner/manage` | OWNER |
| [x] | `PUT /api/v1/owner/bookings/{id}/status` | `PUT /api/bookings/owner/status/:id` | OWNER |
| [x] | `GET /api/v1/bookings/{id}` | `GET /api/bookings/:id` | Login |

- [x] Tìm kiếm: chỉ sân `HoatDong`, tìm chứa chuỗi không phân biệt hoa thường và dấu (`unaccent` + `ILIKE`). `details` trả mọi trạng thái.
- [x] `imageUrl` chuẩn hóa về `/uploads/courts/<file>`, không hợp lệ thì `""`.
- [x] `availability`: `status` là `Full` nếu `availableCount <= 0`; `Available` nếu lịch `Mo` và có giá; `NoPrice` nếu `Mo` chưa có giá; còn lại `Closed`. `finalPrice` = `price` hoặc `0`. `bookedCount` tính đơn `cho_xac_nhan`, `da_xac_nhan`, `hoan_thanh`.
- [x] Đặt sân kiểm tra theo thứ tự: đủ thông tin → ngày hợp lệ, không quá khứ → **khóa dòng sân** (`CourtRepository.findForUpdate`) → `quantity` từ 1 đến sức chứa → lịch `Mo` → còn chỗ → có giá.
- [x] Tạo booking `cho_xac_nhan` và payment `chua_thanh_toan`; `paymentMethod` khác `vnpay` thì `tai_san` và `amount = totalPrice`, `vnpay` thì `amount` = cọc. Trả 201.
- [x] Chỉ hủy được đơn `cho_xac_nhan` của mình.
- [x] Chủ sân: `cho_xac_nhan` → `da_xac_nhan` | `da_huy`; `da_xac_nhan` → `hoan_thanh`.
- [x] `summary`: `totalBookings, pendingBookings, confirmedBookings, completedBookings, cancelledBookings, paidBookings, todayBookings, revenueToday, totalRevenue, onlineDepositRevenue`. Doanh thu bỏ đơn hủy. Bản Spring tính "hôm nay" theo giờ Việt Nam (bản Node theo UTC).
- [x] Thông báo lỗi lấy nguyên văn từ `datSan.controller.js`.

## 6. Đánh giá (3)

| ✓ | API mới | API cũ | Quyền |
|---|---|---|---|
| [x] | `GET /api/v1/courts/{courtId}/reviews` | `GET /api/reviews/court/:sanId` | Mở |
| [x] | `GET /api/v1/courts/{courtId}/reviews/eligibility` | `.../my-eligibility` | Login |
| [x] | `POST /api/v1/courts/{courtId}/reviews` | `POST /api/reviews/court/:sanId` | Login |

- [x] Chỉ đơn `da_xac_nhan` hoặc `hoan_thanh` của mình (`Chỉ khách đã đặt sân mới được đánh giá`).
- [x] `rating` nguyên 1–5; `comment` tối đa 1000 ký tự, rỗng lưu `null`; mỗi đơn một đánh giá (`Đơn đặt sân này đã được đánh giá`). Tạo xong trả 201.

## 7. Thanh toán (6)

| ✓ | API mới | API cũ | Quyền |
|---|---|---|---|
| [x] | `GET /api/v1/payments/online/availability` | `.../online/available` | Mở |
| [x] | `GET /api/v1/payments/vnpay/availability` | `.../vnpay/available` | Mở |
| [x] | `GET /api/v1/payments/vnpay/ipn` | `.../vnpay/ipn` | Mở |
| [x] | `GET /api/v1/payments/vnpay/return` | `.../vnpay/return` | Login |
| [x] | `GET /api/v1/payments/{bookingId}/status` | `GET /api/payments/:datSanId/status` | Login |
| [x] | `POST /api/v1/payments/{bookingId}/online` | `.../start-online` | Login |

- [x] Cọc 30%, làm tròn, tối thiểu 1.000đ.
- [x] Đã cấu hình khi `TMN_CODE` ≥ 4 ký tự, `HASH_SECRET` ≥ 8 ký tự, không phải giá trị mẫu.
- [x] HMAC-SHA512 trên tham số sắp theo tên, bỏ giá trị rỗng, khoảng trắng mã hóa thành `+`. So chữ ký với Node, gồm ký tự `! ' ( ) * ~`.
- [x] `vnp_Amount` = tiền × 100; `vnp_TxnRef` = `bookingId` + millis; hết hạn 15 phút; GMT+7; `vnp_OrderInfo` bỏ dấu, tối đa 255.
- [x] IPN trả `RspCode`: `97` (400), `01`, `00`, `99` (500). Tham số `vnp_*` và tên field `RspCode, Message` do VNPay quy định, **không đổi**.
- [x] Thành công (`00`): `da_thanh_toan`, ghi `paidAt`, đơn `cho_xac_nhan` → `da_xac_nhan`; gọi lại không đổi kết quả.
- [ ] Đăng ký lại URL IPN mới với VNPay.

## Khác biệt có chủ đích so với bản Node

- **Sửa lỗi tiền:** `vnpay/ipn` và `vnpay/return` đối chiếu `vnp_Amount` với tiền cọc; sai thì IPN trả `04`, return trả 400 `Số tiền thanh toán không khớp`.
- **Sửa lỗi tiền:** hủy đơn không xóa trạng thái `da_thanh_toan` của khoản đã nhận.
- "Hôm nay" trong thống kê chủ sân tính theo giờ Việt Nam (bản Node theo UTC).
- Các đơn trùng ngày giờ được xếp theo ID.
- Khung giờ dùng cho lịch phải thuộc sân đó hoặc là khung mẫu; khung lặp trong một lần gửi báo `Khung giờ bị trùng`.
- Dữ liệu sai định dạng trả 400 thay vì 500.

## Việc còn lại

- [x] Sửa bản sao `frontend/` theo đường dẫn và tên field mới, Spring Boot phục vụ ở cổng 5001; đã thử đăng nhập, quản lý sân, đặt sân trên Chrome.
- [ ] Đăng ký VNPay sandbox và điền `VNPAY_TMN_CODE`, `VNPAY_HASH_SECRET`; thử thanh toán thật.
- [ ] Chép lại dữ liệu từ MySQL ngay trước khi chuyển hẳn.
- [ ] Form đăng ký có ô số điện thoại nhưng không gửi lên server.
