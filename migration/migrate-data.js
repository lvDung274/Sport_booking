// Copies all rows from MySQL (read-only) into the empty PostgreSQL tables created by Flyway.
// Runs in one PostgreSQL transaction: any error or mismatch rolls everything back.
const path = require("path");
const dotenv = require("dotenv");
const mysql = require("mysql2/promise");
const { Client, types } = require("pg");
const { pgConfig } = require("./pg-config");

// Keep date/time values as strings on both sides to avoid time-zone shifts.
for (const oid of [1082, 1083, 1114]) types.setTypeParser(oid, (v) => v);

// Parent tables first (foreign key order): [MySQL table, PostgreSQL table, {MySQL column: PostgreSQL column}].
const TABLES = [
  ["loaisan", "court_types", { loaiSanId: "id", tenLoai: "name" }],
  ["nguoidung", "users", { nguoiDungId: "id", ten: "name", email: "email", matKhau: "password_hash",
    phone: "phone", gioiTinh: "gender", role: "role", ngayTao: "created_at" }],
  ["diachi", "addresses", { diaChiId: "id", tinhThanh: "province", quanHuyen: "district", phuongXa: "ward",
    diaChiChiTiet: "street", viDo: "latitude", kinhDo: "longitude" }],
  ["san", "courts", { sanId: "id", chuSanId: "owner_id", loaiSanId: "court_type_id", diaChiId: "address_id",
    tenSan: "name", moTa: "description", hinhAnh: "image_url", soLuongSan: "quantity", tinhTrang: "status",
    ngayTaoSan: "created_at" }],
  ["khunggio", "time_slots", { khungGioId: "id", sanId: "court_id", gioBatDau: "start_time", gioKetThuc: "end_time" }],
  ["giasan", "court_prices", { giaSanId: "id", sanId: "court_id", khungGioId: "time_slot_id",
    thuTrongTuan: "day_of_week", gia: "price" }],
  ["lichsan", "court_schedules", { lichSanId: "id", sanId: "court_id", khungGioId: "time_slot_id",
    ngay: "schedule_date", trangThai: "status" }],
  ["datsan", "bookings", { datSanId: "id", nguoiDungId: "user_id", sanId: "court_id", khungGioId: "time_slot_id",
    ngayDat: "booking_date", soLuong: "quantity", tongTien: "total_price", trangThai: "status" }],
  ["thanhtoan", "payments", { thanhToanId: "id", datSanId: "booking_id", nguoiDungId: "user_id", soTien: "amount",
    phuongThuc: "method", maGiaoDich: "transaction_code", trangThaiTT: "status", ngayTT: "paid_at",
    ngayTao: "created_at" }],
  ["danhgia", "reviews", { danhGiaId: "id", nguoiDungId: "user_id", sanId: "court_id", datSanId: "booking_id",
    soSao: "rating", noiDung: "comment", ngayDG: "created_at" }],
];

// --verify: only compare the existing PostgreSQL data with MySQL, write nothing.
const VERIFY_ONLY = process.argv.includes("--verify");

(async () => {
  const src = dotenv.parse(require("fs").readFileSync(path.join(__dirname, "..", "backend", ".env")));
  const my = await mysql.createConnection({
    host: src.DB_HOST || "localhost",
    port: Number(src.DB_PORT || 3306),
    user: src.DB_USER || "root",
    password: src.DB_PASSWORD,
    database: src.DB_NAME || "thethao1",
    ssl: { rejectUnauthorized: false }, // local server with a self-signed certificate
    dateStrings: true,
  });
  const pg = new Client(pgConfig());
  await pg.connect();

  try {
    // One consistent snapshot of the source, opened read-only.
    await my.query("START TRANSACTION WITH CONSISTENT SNAPSHOT, READ ONLY");
    await pg.query("BEGIN");

    for (const [from, to, columns] of TABLES) {
      if (!VERIFY_ONLY) {
        const { rows: [{ n }] } = await pg.query(`SELECT COUNT(*)::int AS n FROM ${to}`);
        if (n > 0) throw new Error(`Table ${to} already has ${n} rows; refusing to copy.`);
      }

      const [rows, fields] = await my.query(`SELECT * FROM \`${from}\` ORDER BY 1`);
      const source = fields.map((f) => f.name);
      const target = source.map((c) => {
        if (!columns[c]) throw new Error(`Unmapped MySQL column ${from}.${c}`);
        return columns[c];
      });
      const params = target.map((_, i) => `$${i + 1}`).join(", ");
      for (const row of VERIFY_ONLY ? [] : rows) {
        await pg.query(
          `INSERT INTO ${to} (${target.join(", ")}) VALUES (${params})`,
          source.map((c) => row[c])
        );
      }

      // Compare every value, not only the row count.
      const { rows: copied } = await pg.query(`SELECT ${target.join(", ")} FROM ${to} ORDER BY 1`);
      if (copied.length !== rows.length) throw new Error(`${to}: row count ${copied.length} != ${rows.length}`);
      rows.forEach((row, i) => {
        source.forEach((c, j) => {
          if (String(row[c]) !== String(copied[i][target[j]])) {
            throw new Error(`${to} row ${row[source[0]]}: column ${target[j]} differs`);
          }
        });
      });

      // New records must continue after the MySQL AUTO_INCREMENT value, so old IDs are never reused.
      const [[status]] = await my.query("SHOW CREATE TABLE ??", [from]);
      const next = Number(/AUTO_INCREMENT=(\d+)/.exec(status["Create Table"])?.[1] || 1);
      const maxId = rows.length ? Number(rows[rows.length - 1][source[0]]) : 0;
      if (!VERIFY_ONLY) await pg.query(
        `ALTER TABLE ${to} ALTER COLUMN ${target[0]} RESTART WITH ${Math.max(next, maxId + 1)}`
      );
      console.log(`${from} -> ${to}: ${rows.length} rows, verified`);
    }

    await pg.query(VERIFY_ONLY ? "ROLLBACK" : "COMMIT");
    console.log("Done.");
  } catch (e) {
    await pg.query("ROLLBACK");
    throw e;
  } finally {
    await my.end();
    await pg.end();
  }
})().catch((e) => { console.error(e.message); process.exit(1); });
