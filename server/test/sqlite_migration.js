const assert = require("assert");
const fs = require("fs");
const os = require("os");
const path = require("path");
const { spawnSync } = require("child_process");
const { createDatabase } = require("../src/db");

const sourcePath = process.env.SOURCE_DATABASE_PATH;
if (!sourcePath) throw new Error("SOURCE_DATABASE_PATH is required");

const source = JSON.parse(fs.readFileSync(sourcePath, "utf8"));
const tempDirectory = fs.mkdtempSync(path.join(os.tmpdir(), "tongpin-migration-test-"));
const legacyPath = path.join(tempDirectory, "tongpin.json");
const sqlitePath = path.join(tempDirectory, "tongpin.sqlite");

function sqlite(sql) {
  const result = spawnSync("sqlite3", ["-batch", "-noheader", "-separator", "|", sqlitePath], {
    input: sql,
    encoding: "utf8"
  });
  if (result.status !== 0) throw new Error(result.stderr || "sqlite3 failed");
  return result.stdout.trim();
}

try {
  fs.copyFileSync(sourcePath, legacyPath);
  const db = createDatabase(sqlitePath);
  const firstDeviceId = Object.keys(source.devices || {})[0];
  if (firstDeviceId) {
    assert.strictEqual(db.getDevice(firstDeviceId).id, firstDeviceId);
    assert.ok(db.getPairingState(firstDeviceId, Date.now()));
  }
  db.close();

  assert.strictEqual(sqlite("PRAGMA journal_mode;"), "wal");
  const counts = new Map(
    sqlite("SELECT collection, count(*) FROM records GROUP BY collection ORDER BY collection;")
      .split(/\r?\n/)
      .filter(Boolean)
      .map((line) => {
        const [collection, count] = line.split("|");
        return [collection, Number(count)];
      })
  );
  for (const collection of ["devices", "invitations", "statuses", "presence", "events", "locations", "location_events"]) {
    const expected = Array.isArray(source[collection])
      ? source[collection].length
      : Object.keys(source[collection] || {}).length;
    assert.strictEqual(counts.get(collection) || 0, expected, `${collection} migration count`);
  }
  const mode = fs.statSync(sqlitePath).mode & 0o777;
  assert.strictEqual(mode, 0o600);
  console.log("SQLite migration test passed: WAL enabled and all records preserved");
} finally {
  fs.rmSync(tempDirectory, { recursive: true, force: true });
}
