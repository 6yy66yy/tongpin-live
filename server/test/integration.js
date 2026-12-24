const assert = require("assert");
const fs = require("fs");
const os = require("os");
const path = require("path");
const http = require("http");
const WebSocket = require("ws");
const { createTongpinServer } = require("../src/app");

function request(port, method, route, body, credentials) {
  return new Promise((resolve, reject) => {
    const data = body === undefined ? null : Buffer.from(JSON.stringify(body));
    const headers = { Accept: "application/json" };
    if (data) {
      headers["Content-Type"] = "application/json";
      headers["Content-Length"] = data.length;
    }
    if (credentials) headers.Authorization = `Bearer ${credentials.deviceId}.${credentials.deviceToken}`;
    const req = http.request({ host: "127.0.0.1", port, method, path: route, headers }, (res) => {
      const chunks = [];
      res.on("data", (chunk) => chunks.push(chunk));
      res.on("end", () => {
        const json = JSON.parse(Buffer.concat(chunks).toString("utf8"));
        resolve({ status: res.statusCode, body: json });
      });
    });
    req.on("error", reject);
    if (data) req.write(data);
    req.end();
  });
}

function openSocket(port, credentials) {
  return new Promise((resolve, reject) => {
    const socket = new WebSocket(`ws://127.0.0.1:${port}/tongpin/ws`, {
      headers: { Authorization: `Bearer ${credentials.deviceId}.${credentials.deviceToken}` }
    });
    socket.once("open", () => resolve(socket));
    socket.once("error", reject);
  });
}

function waitForMessage(socket, predicate, timeoutMs = 3000) {
  return new Promise((resolve, reject) => {
    const timer = setTimeout(() => {
      socket.off("message", onMessage);
      reject(new Error("Timed out waiting for WebSocket message"));
    }, timeoutMs);
    function onMessage(buffer) {
      const message = JSON.parse(buffer.toString("utf8"));
      if (!predicate(message)) return;
      clearTimeout(timer);
      socket.off("message", onMessage);
      resolve(message);
    }
    socket.on("message", onMessage);
  });
}

async function run() {
  const tempDirectory = fs.mkdtempSync(path.join(os.tmpdir(), "tongpin-test-"));
  const app = createTongpinServer({
    databasePath: path.join(tempDirectory, process.env.TEST_SQLITE === "1" || process.argv.includes("--sqlite") ? "test.sqlite" : "test.db"),
    pairingPepper: "integration-test-pairing-pepper"
  });
  const address = await app.listen(0);
  const port = address.port;
  let ownerSocket;
  let joiningSocket;
  let ownerSecondSocket;

  try {
    const health = await request(port, "GET", "/tongpin/health");
    assert.strictEqual(health.status, 200);
    assert.strictEqual(health.body.ok, true);

    const ownerResponse = await request(port, "POST", "/tongpin/api/v1/devices", { name: "我的手机" });
    const joiningResponse = await request(port, "POST", "/tongpin/api/v1/devices", { name: "对象的手机" });
    assert.strictEqual(ownerResponse.status, 201);
    assert.strictEqual(joiningResponse.status, 201);
    const owner = ownerResponse.body;
    const joining = joiningResponse.body;

    ownerSocket = await openSocket(port, owner);
    joiningSocket = await openSocket(port, joining);

    const invitation = await request(port, "POST", "/tongpin/api/v1/pairing/invitations", {}, owner);
    assert.strictEqual(invitation.status, 201);
    assert.match(invitation.body.code, /^\d{8}$/);

    const pairRequestPromise = waitForMessage(ownerSocket, (message) => message.type === "pair_request");
    const join = await request(port, "POST", "/tongpin/api/v1/pairing/join", { code: invitation.body.code }, joining);
    assert.strictEqual(join.status, 200);
    const pairRequest = await pairRequestPromise;
    assert.strictEqual(pairRequest.device.name, "对象的手机");

    const pairedPromise = waitForMessage(joiningSocket, (message) => message.type === "paired");
    const approve = await request(port, "POST", "/tongpin/api/v1/pairing/respond", {
      invitationId: invitation.body.invitationId,
      approved: true
    }, owner);
    assert.strictEqual(approve.status, 200);
    await pairedPromise;

    const renamed = await request(port, "PATCH", "/tongpin/api/v1/me", { name: "我的新手机" }, owner);
    assert.strictEqual(renamed.status, 200);
    assert.strictEqual(renamed.body.device.name, "我的新手机");

    const partnerStatusPromise = waitForMessage(ownerSocket, (message) => message.type === "partner_status");
    const statusAckPromise = waitForMessage(joiningSocket, (message) => message.type === "status_ack");
    const startedAt = Date.now();
    joiningSocket.send(JSON.stringify({
      type: "status",
      messageId: "message-status-integration-1",
      status: {
        eventId: "event-integration-1",
        kind: "foreground_app",
        packageName: "com.tencent.mm",
        appName: "微信",
        startedAt,
        screenState: "unlocked",
        batteryPercent: 82,
        isCharging: true
      }
    }));
    const partnerStatus = await partnerStatusPromise;
    const statusAck = await statusAckPromise;
    assert.strictEqual(partnerStatus.status.appName, "微信");
    assert.strictEqual(statusAck.messageId, "message-status-integration-1");

    const feed = await request(port, "GET", "/tongpin/api/v1/feed?limit=10", undefined, owner);
    assert.strictEqual(feed.status, 200);
    assert.strictEqual(feed.body.partner.name, "对象的手机");
    assert.strictEqual(feed.body.status.packageName, "com.tencent.mm");
    assert.strictEqual(feed.body.status.deviceName, "对象的手机");
    assert.strictEqual(feed.body.events[0].deviceName, "对象的手机");

    const selfEmptyFeed = await request(port, "GET", "/tongpin/api/v1/feed?scope=self&limit=10", undefined, owner);
    assert.strictEqual(selfEmptyFeed.status, 200);
    assert.strictEqual(selfEmptyFeed.body.events.length, 0);
    assert.strictEqual(selfEmptyFeed.body.partner, null);

    const ownStatusAckPromise = waitForMessage(ownerSocket, (message) => message.type === "status_ack");
    ownerSocket.send(JSON.stringify({
      type: "status",
      messageId: "message-status-integration-owner",
      status: {
        eventId: "event-integration-owner",
        kind: "foreground_app",
        packageName: "com.example.owner",
        appName: "自己的应用",
        startedAt: Date.now(),
        screenState: "unlocked"
      }
    }));
    const ownStatusAck = await ownStatusAckPromise;
    assert.strictEqual(ownStatusAck.messageId, "message-status-integration-owner");
    const selfFeed = await request(port, "GET", "/tongpin/api/v1/feed?scope=self&limit=10", undefined, owner);
    assert.strictEqual(selfFeed.status, 200);
    assert.strictEqual(selfFeed.body.events.length, 1);
    assert.strictEqual(selfFeed.body.events[0].appName, "自己的应用");
    assert.strictEqual(selfFeed.body.events[0].deviceName, "我的新手机");
    assert.strictEqual(selfFeed.body.partner, null);
    assert.strictEqual(feed.body.events.length, 1);

    const renamedPartner = await request(port, "PATCH", "/tongpin/api/v1/me", { name: "对象的新手机" }, joining);
    assert.strictEqual(renamedPartner.status, 200);
    const renamedFeed = await request(port, "GET", "/tongpin/api/v1/feed?limit=10", undefined, owner);
    assert.strictEqual(renamedFeed.body.partner.name, "对象的新手机");
    assert.strictEqual(renamedFeed.body.status.deviceName, "对象的新手机");
    assert.strictEqual(renamedFeed.body.events[0].deviceName, "对象的新手机");
    assert.strictEqual(feed.body.events.length, 1);
    assert.strictEqual(feed.body.devices.length, 1);
    assert.strictEqual(feed.body.devices[0].batteryPercent, 82);
    assert.strictEqual(feed.body.devices[0].isCharging, true);

    const partnerPresencePromise = waitForMessage(ownerSocket, (message) => message.type === "partner_presence");
    const presenceAckPromise = waitForMessage(joiningSocket, (message) => message.type === "presence_ack");
    joiningSocket.send(JSON.stringify({
      type: "presence",
      messageId: "message-presence-integration-1",
      presence: {
        batteryPercent: 79,
        isCharging: false,
        stepsToday: 4321,
      }
    }));
    const partnerPresence = await partnerPresencePromise;
    const presenceAck = await presenceAckPromise;
    assert.strictEqual(partnerPresence.device.batteryPercent, 79);
    assert.strictEqual(presenceAck.messageId, "message-presence-integration-1");
    const presenceFeed = await request(port, "GET", "/tongpin/api/v1/feed?limit=10", undefined, owner);
    assert.strictEqual(presenceFeed.body.devices[0].batteryPercent, 79);
    assert.strictEqual(presenceFeed.body.devices[0].stepsToday, 4321);
    assert.strictEqual(presenceFeed.body.events.length, 1);

    const partnerLocationPromise = waitForMessage(ownerSocket, (message) => message.type === "partner_location");
    const locationAckPromise = waitForMessage(joiningSocket, (message) => message.type === "location_ack");
    joiningSocket.send(JSON.stringify({
      type: "location",
      messageId: "message-location-integration-1",
      location: {
        eventId: "location-integration-1",
        latitude: 31.2304,
        longitude: 121.4737,
        accuracy: 18.5,
        recordedAt: Date.now()
      }
    }));
    const partnerLocation = await partnerLocationPromise;
    const locationAck = await locationAckPromise;
    assert.strictEqual(partnerLocation.location.latitude, 31.2304);
    assert.strictEqual(locationAck.messageId, "message-location-integration-1");
    const locationFeed = await request(port, "GET", "/tongpin/api/v1/location?limit=10", undefined, owner);
    assert.strictEqual(locationFeed.status, 200);
    assert.strictEqual(locationFeed.body.points.length, 1);
    assert.strictEqual(locationFeed.body.current.longitude, 121.4737);
    const ownLocationFeed = await request(port, "GET", "/tongpin/api/v1/location?scope=self&limit=10", undefined, joining);
    assert.strictEqual(ownLocationFeed.status, 200);
    assert.strictEqual(ownLocationFeed.body.partner, null);
    assert.strictEqual(ownLocationFeed.body.points.length, 1);
    assert.strictEqual(ownLocationFeed.body.current.latitude, 31.2304);
    const ownerOwnLocationFeed = await request(port, "GET", "/tongpin/api/v1/location?scope=self&limit=10", undefined, owner);
    assert.strictEqual(ownerOwnLocationFeed.body.points.length, 0);
    const locationAwareFeed = await request(port, "GET", "/tongpin/api/v1/feed?limit=10", undefined, owner);
    assert.strictEqual(locationAwareFeed.body.devices[0].isLocationSource, true);

    const ownerSecondResponse = await request(port, "POST", "/tongpin/api/v1/devices", { name: "我的第二台设备" });
    const ownerSecond = ownerSecondResponse.body;
    ownerSecondSocket = await openSocket(port, ownerSecond);
    const deviceInvitation = await request(port, "POST", "/tongpin/api/v1/pairing/invitations", { kind: "device" }, owner);
    assert.strictEqual(deviceInvitation.status, 201);
    const deviceRequestPromise = waitForMessage(ownerSocket, (message) => message.type === "pair_request" && message.kind === "device");
    await request(port, "POST", "/tongpin/api/v1/pairing/join", { code: deviceInvitation.body.code }, ownerSecond);
    await deviceRequestPromise;
    const secondPairedPromise = waitForMessage(ownerSecondSocket, (message) => message.type === "paired");
    await request(port, "POST", "/tongpin/api/v1/pairing/respond", {
      invitationId: deviceInvitation.body.invitationId,
      approved: true
    }, owner);
    await secondPairedPromise;
    const aggregatedStatusPromise = waitForMessage(joiningSocket, (message) => message.type === "partner_status" && message.status.appName === "第二台设备 App");
    ownerSecondSocket.send(JSON.stringify({
      type: "status",
      status: {
        eventId: "second-device-status",
        kind: "foreground_app",
        packageName: "com.example.second",
        appName: "第二台设备 App",
        startedAt: Date.now(),
        screenState: "unlocked",
        batteryPercent: 54,
        isCharging: false,
      }
    }));
    await aggregatedStatusPromise;
    const aggregatedFeed = await request(port, "GET", "/tongpin/api/v1/feed?limit=10", undefined, joining);
    assert.strictEqual(aggregatedFeed.body.events.some((event) => event.appName === "第二台设备 App"), true);
    assert.strictEqual(aggregatedFeed.body.devices.length, 2);
    assert.strictEqual(aggregatedFeed.body.devices.some((device) => device.name === "我的第二台设备" && device.batteryPercent === 54), true);

    const duplicateLocationPromise = waitForMessage(joiningSocket, (message) => message.type === "partner_location" && message.location.eventId === "same-location-id");
    ownerSocket.send(JSON.stringify({
      type: "location",
      location: {
        eventId: "same-location-id",
        latitude: 31.2204,
        longitude: 121.4637,
        accuracy: 20,
        recordedAt: Date.now()
      }
    }));
    await duplicateLocationPromise;
    const secondDuplicateLocationPromise = waitForMessage(joiningSocket, (message) => message.type === "partner_location" && message.location.eventId === "same-location-id");
    ownerSecondSocket.send(JSON.stringify({
      type: "location",
      location: {
        eventId: "same-location-id",
        latitude: 31.2204,
        longitude: 121.4637,
        accuracy: 20,
        recordedAt: Date.now()
      }
    }));
    await secondDuplicateLocationPromise;
    const aggregatedLocations = await request(port, "GET", "/tongpin/api/v1/location?limit=10", undefined, joining);
    assert.strictEqual(aggregatedLocations.body.points.filter((point) => point.eventId === "same-location-id").length, 2);

    const locationRequestedPromise = waitForMessage(ownerSocket, (message) => message.type === "location_requested");
    const requestLocationAckPromise = waitForMessage(joiningSocket, (message) => message.type === "request_location_ack");
    joiningSocket.send(JSON.stringify({ type: "request_location", messageId: "message-request-location-1" }));
    const locationRequested = await locationRequestedPromise;
    const requestLocationAck = await requestLocationAckPromise;
    assert.strictEqual(locationRequested.requestId, "message-request-location-1");
    assert.strictEqual(requestLocationAck.messageId, "message-request-location-1");

    const unpair = await request(port, "POST", "/tongpin/api/v1/unpair", {}, owner);
    assert.strictEqual(unpair.status, 200);
    const pairing = await request(port, "GET", "/tongpin/api/v1/pairing", undefined, joining);
    assert.strictEqual(pairing.body.state, "unpaired");
    const secondPairing = await request(port, "GET", "/tongpin/api/v1/pairing", undefined, ownerSecond);
    assert.strictEqual(secondPairing.body.state, "unpaired");

    // Owner cancels a waiting invitation: the code must stop working immediately.
    const cancelledInvitation = await request(port, "POST", "/tongpin/api/v1/pairing/invitations", {}, owner);
    assert.strictEqual(cancelledInvitation.status, 201);
    const cancel = await request(port, "POST", "/tongpin/api/v1/pairing/cancel", {}, owner);
    assert.strictEqual(cancel.status, 200);
    assert.strictEqual(cancel.body.cancelled, 1);
    const ownerPairingAfterCancel = await request(port, "GET", "/tongpin/api/v1/pairing", undefined, owner);
    assert.strictEqual(ownerPairingAfterCancel.body.state, "unpaired");
    const joinCancelled = await request(port, "POST", "/tongpin/api/v1/pairing/join", { code: cancelledInvitation.body.code }, joining);
    assert.strictEqual(joinCancelled.status, 404);
    // Cancelling again is a no-op, not an error.
    const cancelAgain = await request(port, "POST", "/tongpin/api/v1/pairing/cancel", {}, owner);
    assert.strictEqual(cancelAgain.status, 200);
    assert.strictEqual(cancelAgain.body.cancelled, 0);

    // Joiner withdraws a pending request: the owner goes back to unpaired.
    const withdrawInvitation = await request(port, "POST", "/tongpin/api/v1/pairing/invitations", {}, owner);
    assert.strictEqual(withdrawInvitation.status, 201);
    const joinWithdraw = await request(port, "POST", "/tongpin/api/v1/pairing/join", { code: withdrawInvitation.body.code }, joining);
    assert.strictEqual(joinWithdraw.status, 200);
    const withdraw = await request(port, "POST", "/tongpin/api/v1/pairing/cancel", {}, joining);
    assert.strictEqual(withdraw.status, 200);
    assert.strictEqual(withdraw.body.cancelled, 1);
    const ownerPairingAfterWithdraw = await request(port, "GET", "/tongpin/api/v1/pairing", undefined, owner);
    assert.strictEqual(ownerPairingAfterWithdraw.body.state, "unpaired");

    // Recovery: re-pair, then partner-assisted reclaim after a reinstall.
    const rePairInvite = await request(port, "POST", "/tongpin/api/v1/pairing/invitations", {}, owner);
    await request(port, "POST", "/tongpin/api/v1/pairing/join", { code: rePairInvite.body.code }, joining);
    await request(port, "POST", "/tongpin/api/v1/pairing/respond", { invitationId: rePairInvite.body.invitationId, approved: true }, owner);
    const ownerRecoveryCode = await request(port, "POST", "/tongpin/api/v1/recovery/code", {}, owner);
    assert.strictEqual(ownerRecoveryCode.status, 201);
    assert.match(ownerRecoveryCode.body.code, /^[0-9A-F]{4}(-[0-9A-F]{4}){4}$/);

    const recoveryInvite = await request(port, "POST", "/tongpin/api/v1/pairing/invitations", { kind: "recovery" }, owner);
    assert.strictEqual(recoveryInvite.status, 201);
    const reinstalled = (await request(port, "POST", "/tongpin/api/v1/devices", { name: "对象的新手机" })).body;
    const recoveryJoin = await request(port, "POST", "/tongpin/api/v1/pairing/join", { code: recoveryInvite.body.code }, reinstalled);
    assert.strictEqual(recoveryJoin.status, 200);
    assert.strictEqual(recoveryJoin.body.kind, "recovery");
    const recoveryApprove = await request(port, "POST", "/tongpin/api/v1/pairing/respond", { invitationId: recoveryInvite.body.invitationId, approved: true }, owner);
    assert.strictEqual(recoveryApprove.status, 200);
    const reinstalledPairing = await request(port, "GET", "/tongpin/api/v1/pairing", undefined, reinstalled);
    assert.strictEqual(reinstalledPairing.body.state, "paired");
    // The old install's token is revoked.
    const oldJoiningPairing = await request(port, "GET", "/tongpin/api/v1/pairing", undefined, joining);
    assert.strictEqual(oldJoiningPairing.status, 401);

    // Recovery code claim: a fresh device reclaims the owner's member.
    const ownerReinstalled = (await request(port, "POST", "/tongpin/api/v1/devices", { name: "我的新手机2" })).body;
    const claimWrong = await request(port, "POST", "/tongpin/api/v1/recovery/claim", { code: "0000-0000-0000-0000-0000" }, ownerReinstalled);
    assert.strictEqual(claimWrong.status, 404);
    const claim = await request(port, "POST", "/tongpin/api/v1/recovery/claim", { code: ownerRecoveryCode.body.code }, ownerReinstalled);
    assert.strictEqual(claim.status, 200);
    assert.strictEqual(claim.body.paired, true);
    const claimedPairing = await request(port, "GET", "/tongpin/api/v1/pairing", undefined, ownerReinstalled);
    assert.strictEqual(claimedPairing.body.state, "paired");
    const oldOwnerPairing = await request(port, "GET", "/tongpin/api/v1/pairing", undefined, owner);
    assert.strictEqual(oldOwnerPairing.status, 401);

    console.log("Integration test passed: pair, approve, relay, persist, unpair, cancel, recovery");
  } finally {
    if (ownerSocket) ownerSocket.terminate();
    if (joiningSocket) joiningSocket.terminate();
    if (ownerSecondSocket) ownerSecondSocket.terminate();
    await app.close();
    fs.rmSync(tempDirectory, { recursive: true, force: true });
  }
}

run().catch((error) => {
  console.error(error);
  process.exit(1);
});
