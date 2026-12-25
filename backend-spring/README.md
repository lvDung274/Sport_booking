# Sport Booking - backend Spring Boot

Java 26, Spring Boot 4, Gradle, PostgreSQL. Giao diện web nằm trong `src/main/resources/static`.

## Chạy trên IntelliJ IDEA

1. **File > Open**, chọn đúng thư mục `backend-spring` (không chọn thư mục gốc của repo), chọn **Trust Project**.
2. **Settings > Build, Execution, Deployment > Build Tools > Gradle**: đặt **Gradle JVM** là JDK 26.
3. **File > Project Structure > Project**: đặt **SDK** là JDK 26.
4. Đợi Gradle nạp xong, chạy task **bootRun** trong cửa sổ Gradle (**Tasks > application > bootRun**).
5. Mở http://localhost:5001

## Cấu hình

Sao chép `.env.example` thành `.env` và điền `DB_PASSWORD`, `JWT_SECRET` (ít nhất 32 ký tự).
File `.env` không được commit. PostgreSQL cần đang chạy và đã có database `thethao1`;
Flyway tự tạo bảng khi khởi động.

Chuyển dữ liệu từ MySQL (chỉ làm trên database trống, sau khi đã chạy ứng dụng một lần):

```
cd ../migration
npm install
node migrate-data.js
```

## Dòng lệnh

```
.\gradlew bootRun
```
