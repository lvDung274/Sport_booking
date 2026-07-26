-- Thêm loại sân mới (chạy trên DB thethao1 đã có 3 loại cũ)
USE thethao1;

INSERT IGNORE INTO LoaiSan (tenLoai) VALUES
('Bóng bàn'),
('Bóng rổ'),
('Bóng chuyền'),
('Tennis'),
('Bơi lội');
