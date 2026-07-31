const assert = require("assert");
const https = require("https");
const WebSocket = require("ws");

const remoteBase = process.env.TONGPIN_REMOTE_BASE;
if (!remoteBase) {
  console.error("Set TONGPIN_REMOTE_BASE before running the remote integration test.");
  process.exit(2);
}
const base = remoteBase.replace(/\/$/, "");
const agent = new https.Agent({ rejectUnauthorized: false });

function request(method, route, body, credentials) {
  return new Promise((resolve, reject) => {
    const data = body === undefined ? null : Buffer.from(JSON.stringify(body));
    const headers = { Accept: "application/json" };
    if (data) {
      headers["Content-Type"] = "application/json";
      headers["Content-Length"] = data.length;
    }
    if (credentials) headers.Authorization = `Bearer ${credentials.deviceId}.${credentials.deviceToken}`;
    const req = https.request(`${base}${route}`, { method, headers, agent }, (res) => {
      const chunks = [];
      res.on("data", (chunk) => chunks.push(chunk));
      res.on("end", () => resolve({ status: res.statusCode, body: JSON.parse(Buffer.concat(chunks).toString("utf8")) }));
    });
    req.setTimeout(15_000, () => req.destroy(new Error("request timeout")));
    req.on("error", reject);
    if (data) req.write(data);
    req.end();
  });
}

function openSocket(credentials) {
  return new Promise((resolve, reject) => {
    const socket = new WebSocket(`${base.replace("https://", "wss://")}/ws`, {
      rejectUnauthorized: false,
      headers: { Authorization: `Bearer ${credentials.deviceId}.${credentials.deviceToken}` }
    });
    socket.once("open", () => resolve(socket));
    socket.once("error", reject);
  });
}

function nextMessage(socket, predicate) {
  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => reject(new Error("websocket message timeout")), 10_000);
    const listener = (buffer) => {
      const message = JSON.parse(buffer.toString("utf8"));
      if (!predicate(message)) return;
      clearTimeout(timer);
      socket.off("message", listener);
      resolve(message);
    };
    socket.on("message", listener);
  });
}

async function run() {
  const health = await request("GET", "/health");
  assert.strictEqual(health.body.ok, true);
  const owner = (await request("POST", "/api/v1/devices", { name: "远程测试甲" })).body;
  const joining = (await request("POST", "/api/v1/devices", { name: "远程测试乙" })).body;
  const ownerSocket = await openSocket(owner);
  const joiningSocket = await openSocket(joining);
  const invitation = (await request("POST", "/api/v1/pairing/invitations", {}, owner)).body;
  const requestMessage = nextMessage(ownerSocket, (message) => message.type === "pair_request");
  await request("POST", "/api/v1/pairing/join", { code: invitation.code }, joining);
  await requestMessage;
  const paired = nextMessage(joiningSocket, (message) => message.type === "paired");
  await request("POST", "/api/v1/pairing/respond", { invitationId: invitation.invitationId, approved: true }, owner);
  await paired;
  const partnerStatus = nextMessage(ownerSocket, (message) => message.type === "partner_status");
  joiningSocket.send(JSON.stringify({
    type: "status",
    status: {
      eventId: "remote-smoke-event",
      kind: "foreground_app",
      packageName: "com.example.remote",
      appName: "远程测试 App",
      startedAt: Date.now(),
      screenState: "unlocked",
      batteryPercent: 77,
      isCharging: true
    }
  }));
  const status = await partnerStatus;
  assert.strictEqual(status.status.appName, "远程测试 App");
  const feed = await request("GET", "/api/v1/feed?limit=10", undefined, owner);
  assert.strictEqual(feed.body.status.appName, "远程测试 App");
  assert.strictEqual(feed.body.devices.length, 1);
  assert.strictEqual(feed.body.devices[0].batteryPercent, 77);
  assert.strictEqual(feed.body.devices[0].isCharging, true);
  const presence = nextMessage(joiningSocket, (message) => message.type === "partner_presence");
  ownerSocket.send(JSON.stringify({
    type: "presence",
    presence: { batteryPercent: 73, isCharging: false }
  }));
  const presenceMessage = await presence;
  assert.strictEqual(presenceMessage.device.batteryPercent, 73);
  const partnerLocation = nextMessage(ownerSocket, (message) => message.type === "partner_location");
  joiningSocket.send(JSON.stringify({
    type: "location",
    location: {
      eventId: "remote-smoke-location",
      latitude: 30.2741,
      longitude: 120.1551,
      accuracy: 25,
      recordedAt: Date.now()
    }
  }));
  const location = await partnerLocation;
  assert.strictEqual(location.location.eventId, "remote-smoke-location");
  const locationFeed = await request("GET", "/api/v1/location?limit=10", undefined, owner);
  assert.strictEqual(locationFeed.body.current.eventId, "remote-smoke-location");
  await request("POST", "/api/v1/unpair", {}, owner);
  ownerSocket.terminate();
  joiningSocket.terminate();
  console.log("Remote integration test passed: HTTPS, WSS, pair approval, relay, history");
}

run().catch((error) => {
  console.error(error);
  process.exit(1);
});
