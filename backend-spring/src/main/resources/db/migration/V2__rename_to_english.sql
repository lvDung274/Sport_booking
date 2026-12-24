-- Đổi tên bảng và cột sang tiếng Anh. Chỉ đổi tên, không động đến dữ liệu.

ALTER TABLE nguoi_dung RENAME TO users;
ALTER TABLE users RENAME COLUMN nguoi_dung_id TO id;
ALTER TABLE users RENAME COLUMN ten TO name;
ALTER TABLE users RENAME COLUMN mat_khau TO password_hash;
ALTER TABLE users RENAME COLUMN gioi_tinh TO gender;
ALTER TABLE users RENAME COLUMN ngay_tao TO created_at;

ALTER TABLE loai_san RENAME TO court_types;
ALTER TABLE court_types RENAME COLUMN loai_san_id TO id;
ALTER TABLE court_types RENAME COLUMN ten_loai TO name;

ALTER TABLE dia_chi RENAME TO addresses;
ALTER TABLE addresses RENAME COLUMN dia_chi_id TO id;
ALTER TABLE addresses RENAME COLUMN tinh_thanh TO province;
ALTER TABLE addresses RENAME COLUMN quan_huyen TO district;
ALTER TABLE addresses RENAME COLUMN phuong_xa TO ward;
ALTER TABLE addresses RENAME COLUMN dia_chi_chi_tiet TO street;
ALTER TABLE addresses RENAME COLUMN vi_do TO latitude;
ALTER TABLE addresses RENAME COLUMN kinh_do TO longitude;

ALTER TABLE san RENAME TO courts;
ALTER TABLE courts RENAME COLUMN san_id TO id;
ALTER TABLE courts RENAME COLUMN chu_san_id TO owner_id;
ALTER TABLE courts RENAME COLUMN loai_san_id TO court_type_id;
ALTER TABLE courts RENAME COLUMN dia_chi_id TO address_id;
ALTER TABLE courts RENAME COLUMN ten_san TO name;
ALTER TABLE courts RENAME COLUMN mo_ta TO description;
ALTER TABLE courts RENAME COLUMN hinh_anh TO image_url;
ALTER TABLE courts RENAME COLUMN so_luong_san TO quantity;
ALTER TABLE courts RENAME COLUMN tinh_trang TO status;
ALTER TABLE courts RENAME COLUMN ngay_tao_san TO created_at;

ALTER TABLE khung_gio RENAME TO time_slots;
ALTER TABLE time_slots RENAME COLUMN khung_gio_id TO id;
ALTER TABLE time_slots RENAME COLUMN san_id TO court_id;
ALTER TABLE time_slots RENAME COLUMN gio_bat_dau TO start_time;
ALTER TABLE time_slots RENAME COLUMN gio_ket_thuc TO end_time;

ALTER TABLE gia_san RENAME TO court_prices;
ALTER TABLE court_prices RENAME COLUMN gia_san_id TO id;
ALTER TABLE court_prices RENAME COLUMN san_id TO court_id;
ALTER TABLE court_prices RENAME COLUMN khung_gio_id TO time_slot_id;
ALTER TABLE court_prices RENAME COLUMN thu_trong_tuan TO day_of_week;
ALTER TABLE court_prices RENAME COLUMN gia TO price;

ALTER TABLE lich_san RENAME TO court_schedules;
ALTER TABLE court_schedules RENAME COLUMN lich_san_id TO id;
ALTER TABLE court_schedules RENAME COLUMN san_id TO court_id;
ALTER TABLE court_schedules RENAME COLUMN khung_gio_id TO time_slot_id;
ALTER TABLE court_schedules RENAME COLUMN ngay TO schedule_date;
ALTER TABLE court_schedules RENAME COLUMN trang_thai TO status;

ALTER TABLE dat_san RENAME TO bookings;
ALTER TABLE bookings RENAME COLUMN dat_san_id TO id;
ALTER TABLE bookings RENAME COLUMN nguoi_dung_id TO user_id;
ALTER TABLE bookings RENAME COLUMN san_id TO court_id;
ALTER TABLE bookings RENAME COLUMN khung_gio_id TO time_slot_id;
ALTER TABLE bookings RENAME COLUMN ngay_dat TO booking_date;
ALTER TABLE bookings RENAME COLUMN so_luong TO quantity;
ALTER TABLE bookings RENAME COLUMN tong_tien TO total_price;
ALTER TABLE bookings RENAME COLUMN trang_thai TO status;

ALTER TABLE danh_gia RENAME TO reviews;
ALTER TABLE reviews RENAME COLUMN danh_gia_id TO id;
ALTER TABLE reviews RENAME COLUMN nguoi_dung_id TO user_id;
ALTER TABLE reviews RENAME COLUMN san_id TO court_id;
ALTER TABLE reviews RENAME COLUMN dat_san_id TO booking_id;
ALTER TABLE reviews RENAME COLUMN so_sao TO rating;
ALTER TABLE reviews RENAME COLUMN noi_dung TO comment;
ALTER TABLE reviews RENAME COLUMN ngay_dg TO created_at;

ALTER TABLE thanh_toan RENAME TO payments;
ALTER TABLE payments RENAME COLUMN thanh_toan_id TO id;
ALTER TABLE payments RENAME COLUMN dat_san_id TO booking_id;
ALTER TABLE payments RENAME COLUMN nguoi_dung_id TO user_id;
ALTER TABLE payments RENAME COLUMN so_tien TO amount;
ALTER TABLE payments RENAME COLUMN phuong_thuc TO method;
ALTER TABLE payments RENAME COLUMN ma_giao_dich TO transaction_code;
ALTER TABLE payments RENAME COLUMN trang_thai_tt TO status;
ALTER TABLE payments RENAME COLUMN ngay_tt TO paid_at;
ALTER TABLE payments RENAME COLUMN ngay_tao TO created_at;

ALTER INDEX uk_nguoi_dung_email RENAME TO uk_users_email;

-- Tên ràng buộc và sequence do PostgreSQL tự đặt vẫn theo tên cũ, đặt lại theo tên mới
DO $$
DECLARE r RECORD;
BEGIN
    FOR r IN
        SELECT c.conname, t.relname AS tbl,
               t.relname
               || CASE WHEN c.contype = 'p' THEN '' ELSE '_' || (
                    SELECT string_agg(a.attname, '_' ORDER BY k.ord)
                    FROM unnest(c.conkey) WITH ORDINALITY AS k(num, ord)
                    JOIN pg_attribute a ON a.attrelid = c.conrelid AND a.attnum = k.num) END
               || CASE c.contype WHEN 'p' THEN '_pkey' WHEN 'f' THEN '_fkey'
                                 WHEN 'u' THEN '_key' ELSE '_check' END AS new_name
        FROM pg_constraint c
        JOIN pg_class t ON t.oid = c.conrelid
        WHERE c.connamespace = current_schema()::regnamespace
          AND c.contype IN ('p', 'f', 'u', 'c')
          AND t.relname <> 'flyway_schema_history'
    LOOP
        IF r.conname <> r.new_name THEN
            EXECUTE format('ALTER TABLE %I RENAME CONSTRAINT %I TO %I', r.tbl, r.conname, r.new_name);
        END IF;
    END LOOP;

    FOR r IN
        SELECT table_name, pg_get_serial_sequence(table_name, 'id') AS seq
        FROM information_schema.columns
        WHERE table_schema = current_schema() AND column_name = 'id' AND is_identity = 'YES'
    LOOP
        EXECUTE format('ALTER SEQUENCE %s RENAME TO %I', r.seq, r.table_name || '_id_seq');
    END LOOP;
END $$;
