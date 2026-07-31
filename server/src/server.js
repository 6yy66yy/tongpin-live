const fs = require("fs");
const path = require("path");
const { createTongpinServer } = require("./app");

const host = process.env.HOST || "127.0.0.1";
const port = Number(process.env.PORT || 18443);
const databasePath = process.env.DATABASE_PATH || path.resolve(__dirname, "../data/tongpin.db");

fs.mkdirSync(path.dirname(databasePath), { recursive: true });

const app = createTongpinServer({
  databasePath,
  basePath: process.env.BASE_PATH || "/tongpin",
  pairingPepper: process.env.PAIRING_PEPPER
});

app.listen(port, host).then(() => {
  console.log(JSON.stringify({ level: "info", message: "tongpin-live started", host, port }));
}).catch((error) => {
  console.error(error);
  process.exit(1);
});

async function shutdown(signal) {
  console.log(JSON.stringify({ level: "info", message: "tongpin-live stopping", signal }));
  await app.close();
  process.exit(0);
}

process.on("SIGTERM", () => shutdown("SIGTERM"));
process.on("SIGINT", () => shutdown("SIGINT"));
