// Creates the PostgreSQL database if it does not exist. Never drops anything.
const { pgConfig } = require("./pg-config");
const { Client } = require("pg");

(async () => {
  const { database, ...server } = pgConfig();
  const client = new Client({ ...server, database: "postgres" });
  await client.connect();
  const { rowCount } = await client.query("SELECT 1 FROM pg_database WHERE datname = $1", [database]);
  if (rowCount) {
    console.log(`Database "${database}" already exists.`);
  } else {
    await client.query(`CREATE DATABASE ${client.escapeIdentifier(database)} ENCODING 'UTF8' TEMPLATE template0`);
    console.log(`Created database "${database}".`);
  }
  await client.end();
})().catch((e) => { console.error(e.message); process.exit(1); });
