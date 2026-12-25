-- Thêm cột giới tính cho bảng NguoiDung (chạy trên DB đã tồn tại)
USE thethao1;

ALTER TABLE NguoiDung
ADD COLUMN gioiTinh ENUM('Nam', 'Nu', 'Khac') NOT NULL DEFAULT 'Khac' AFTER phone;
