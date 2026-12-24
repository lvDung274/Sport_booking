const path = require("path");
require("dotenv").config({ path: path.join(__dirname, ".env"), quiet: true });

exports.pgConfig = () => {
  if (!process.env.PG_PASSWORD) {
    throw new Error("Missing PG_PASSWORD: create migration/.env (see .env.example).");
  }
  return {
    host: process.env.PG_HOST || "localhost",
    port: Number(process.env.PG_PORT || 5432),
    database: process.env.PG_DATABASE || "thethao1",
    user: process.env.PG_USER || "postgres",
    password: process.env.PG_PASSWORD,
  };
};
