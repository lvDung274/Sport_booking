// Copies the monolith's tables (schema public, read only) into the schemas of the three services.
// Run after the services have started once, so Flyway has created the empty tables.
// One transaction: any error or mismatch rolls everything back. "--verify" only compares.
const { Client } = require("pg");
const { pgConfig } = require("./pg-config");

// [schema, table, columns, select from public]  — parents first
const TABLES = [
  ["auth", "users", "id,name,email,password_hash,phone,gender,role,created_at"],
  ["court", "court_types", "id,name"],
  ["court", "addresses", "id,province,district,ward,street,latitude,longitude"],
  ["court", "courts", "id,owner_id,court_type_id,address_id,name,description,image_url,quantity,status,created_at"],
  ["court", "time_slots", "id,court_id,start_time,end_time"],
  ["court", "court_prices", "id,court_id,time_slot_id,day_of_week,price"],
  ["court", "court_schedules", "id,court_id,time_slot_id,schedule_date,status"],
  ["booking", "bookings", "id,user_id,court_id,time_slot_id,start_time,end_time,booking_date,quantity,total_price,status",
    "SELECT b.id,b.user_id,b.court_id,b.time_slot_id,t.start_time,t.end_time,b.booking_date,b.quantity,b.total_price,b.status " +
    "FROM public.bookings b JOIN public.time_slots t ON t.id = b.time_slot_id"],
  ["booking", "reviews", "id,user_id,court_id,booking_id,rating,comment,created_at"],
  ["booking", "payments", "id,booking_id,user_id,amount,method,transaction_code,status,paid_at,created_at"],
];
const VERIFY_ONLY = process.argv.includes("--verify");

(async () => {
  const pg = new Client(pgConfig());
  await pg.connect();
  try {
    await pg.query("BEGIN ISOLATION LEVEL REPEATABLE READ");
    for (const [schema, table, columns, custom] of TABLES) {
      const to = `${schema}.${table}`;
      const source = custom || `SELECT ${columns} FROM public.${table}`;
      if (!VERIFY_ONLY) {
        const { rows: [{ n }] } = await pg.query(`SELECT COUNT(*)::int AS n FROM ${to}`);
        if (n > 0) throw new Error(`${to} already has ${n} rows; refusing to copy.`);
        await pg.query(`INSERT INTO ${to} (${columns}) ${source}`);
        await pg.query(`SELECT setval(pg_get_serial_sequence('${to}', 'id'), GREATEST((SELECT COALESCE(MAX(id), 0) FROM ${to}), 1))`);
      }
      const { rows: [r] } = await pg.query(`SELECT
          (SELECT COUNT(*)::int FROM (${source}) s) AS source,
          (SELECT COUNT(*)::int FROM ${to}) AS target,
          (SELECT COUNT(*)::int FROM ((${source}) EXCEPT (SELECT ${columns} FROM ${to})) d) AS missing`);
      console.log(`${to.padEnd(24)} source ${r.source}  target ${r.target}  differences ${r.missing}`);
      if (r.source !== r.target || r.missing) throw new Error(`${to} does not match the source`);
    }
    await pg.query("COMMIT");
    console.log(VERIFY_ONLY ? "Verified." : "Copied and verified.");
  } catch (e) {
    await pg.query("ROLLBACK");
    console.error(e.message);
    process.exitCode = 1;
  } finally {
    await pg.end();
  }
})();
