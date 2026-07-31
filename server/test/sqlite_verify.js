const assert = require("assert");
const fs = require("fs");
const { spawnSync } = require("child_process");

const sourcePath = process.env.SOURCE_DATABASE_PATH;
const sqlitePath = process.env.SQLITE_DATABASE_PATH;
if (!sourcePath || !sqlitePath) throw new Error("SOURCE_DATABASE_PATH and SQLITE_DATABASE_PATH are required");

const source = JSON.parse(fs.readFileSync(sourcePath, "utf8"));
function sqlite(sql) {
  const result = spawnSync("sqlite3", ["-batch", "-noheader", "-separator", "|", sqlitePath], {
    input: sql,
    encoding: "utf8"
  });
  if (result.status !== 0) throw new Error(result.stderr || "sqlite3 failed");
  return result.stdout.trim();
}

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
  assert.ok((counts.get(collection) || 0) >= expected, `${collection} has fewer records than the backup`);
}
console.log("Production SQLite verified: WAL enabled and no backup records are missing");
