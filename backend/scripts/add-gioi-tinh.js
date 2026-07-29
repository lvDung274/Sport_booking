const db = require("../config/db");

async function migrate() {
    try {
        const [cols] = await db.execute(
            "SELECT COLUMN_NAME FROM INFORMATION_SCHEMA.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'NguoiDung' AND COLUMN_NAME = 'gioiTinh'"
        );

        if (cols.length > 0) {
            console.log("Cột gioiTinh đã tồn tại, bỏ qua migration.");
            process.exit(0);
        }

        await db.execute(
            "ALTER TABLE NguoiDung ADD COLUMN gioiTinh ENUM('Nam', 'Nu', 'Khac') NOT NULL DEFAULT 'Khac' AFTER phone"
        );

        console.log("Đã thêm cột gioiTinh vào bảng NguoiDung.");
        process.exit(0);
    } catch (err) {
        console.error("Migration thất bại:", err.message);
        process.exit(1);
    }
}

migrate();
