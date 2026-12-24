const http = require("http");
const https = require("https");
const crypto = require("crypto");
const path = require("path");
const { URL } = require("url");
const { WebSocketServer, WebSocket } = require("ws");
const { createDatabase } = require("./db");

const MAX_BODY_BYTES = 32 * 1024;
const PAIRING_TTL_MS = 10 * 60 * 1000;
const EVENT_RETENTION_MS = 24 * 60 * 60 * 1000;

function randomId(bytes = 16) {
  return crypto.randomBytes(bytes).toString("hex");
}

function randomToken() {
  return crypto.randomBytes(32).toString("base64url");
}

function sha256(value) {
  return crypto.createHash("sha256").update(value).digest("hex");
}

function sanitizeName(value) {
  if (typeof value !== "string") return null;
  const name = value.trim();
  if (name.length < 1 || name.length > 24) return null;
  return name;
}

function toPublicStatus(row) {
  if (!row) return null;
  return {
    eventId: row.id || null,
    deviceId: row.device_id || null,
    deviceName: row.device_name || null,
    kind: row.kind,
    packageName: row.package_name || null,
    appName: row.app_name || null,
    startedAt: row.started_at,
    receivedAt: row.received_at,
    screenState: row.screen_state,
    batteryPercent: Number.isFinite(row.battery_percent) ? row.battery_percent : null,
    isCharging: typeof row.is_charging === "boolean" ? row.is_charging : null
  };
}

function toPublicDeviceStatus(device) {
  if (!device) return null;
  const status = device.status || {};
  const presence = device.presence || {};
  const batteryPercent = Number.isFinite(presence.battery_percent)
    ? presence.battery_percent
    : Number.isFinite(presence.batteryPercent)
      ? presence.batteryPercent
      : Number.isFinite(status.battery_percent)
        ? status.battery_percent
        : Number.isFinite(status.batteryPercent) ? status.batteryPercent : null;
  const isCharging = typeof presence.is_charging === "boolean"
    ? presence.is_charging
    : typeof presence.isCharging === "boolean"
      ? presence.isCharging
      : typeof status.is_charging === "boolean"
        ? status.is_charging
        : typeof status.isCharging === "boolean" ? status.isCharging : null;
  const location = device.location || {};
  return {
    id: device.id,
    name: device.name,
    lastSeenAt: device.lastSeenAt || 0,
    batteryPercent,
    isCharging,
    currentAppName: status.app_name || null,
    currentStatusKind: status.kind || null,
    screenState: status.screen_state || "unknown",
    statusReceivedAt: status.received_at || 0,
    stepsToday: Number.isFinite(presence.steps_today) ? presence.steps_today : null,
    batteryUpdatedAt: presence.received_at || status.received_at || 0,
    locationUpdatedAt: location.received_at || 0,
    isLocationSource: Boolean(device.isLocationSource)
  };
}

function toPublicLocation(row) {
  if (!row) return null;
  return {
    eventId: row.id || null,
    deviceId: row.device_id || null,
    deviceName: row.device_name || null,
    latitude: row.latitude,
    longitude: row.longitude,
    accuracy: row.accuracy,
    recordedAt: row.recorded_at,
    receivedAt: row.received_at
  };
}

function parseStatus(value, deviceId, now) {
  if (!value || typeof value !== "object") throw apiError(400, "INVALID_STATUS", "状态格式无效");
  const allowedKinds = new Set(["foreground_app", "private_app", "screen_locked", "screen_on", "sharing_paused"]);
  const allowedScreenStates = new Set(["unlocked", "locked", "unknown"]);
  const kind = typeof value.kind === "string" ? value.kind : "";
  const screenState = typeof value.screenState === "string" ? value.screenState : "unknown";
  if (!allowedKinds.has(kind) || !allowedScreenStates.has(screenState)) {
    throw apiError(400, "INVALID_STATUS", "状态类型无效");
  }
  const startedAt = Number(value.startedAt);
  if (!Number.isFinite(startedAt) || startedAt < now - 24 * 60 * 60 * 1000 || startedAt > now + 60 * 1000) {
    throw apiError(400, "INVALID_STATUS_TIME", "状态时间无效");
  }
  const packageName = typeof value.packageName === "string" ? value.packageName.trim().slice(0, 180) : null;
  const appName = typeof value.appName === "string" ? value.appName.trim().slice(0, 80) : null;
  let batteryPercent = null;
  if (value.batteryPercent !== undefined && value.batteryPercent !== null) {
    batteryPercent = Number(value.batteryPercent);
    if (!Number.isFinite(batteryPercent) || batteryPercent < 0 || batteryPercent > 100) {
      throw apiError(400, "INVALID_BATTERY", "电量无效");
    }
    batteryPercent = Math.trunc(batteryPercent);
  }
  const isCharging = typeof value.isCharging === "boolean" ? value.isCharging : null;
  if (kind === "foreground_app" && (!packageName || !appName)) {
    throw apiError(400, "INVALID_APP_STATUS", "缺少 App 信息");
  }
  return {
    id: typeof value.eventId === "string" && /^[a-zA-Z0-9-]{8,80}$/.test(value.eventId)
      ? value.eventId
      : randomId(),
    deviceId,
    kind,
    packageName: kind === "foreground_app" ? packageName : null,
    appName: kind === "foreground_app" || kind === "private_app" ? appName : null,
    startedAt: Math.trunc(startedAt),
    receivedAt: now,
    screenState,
    batteryPercent,
    isCharging
  };
}

function parsePresence(value, deviceId, now) {
  if (!value || typeof value !== "object") throw apiError(400, "INVALID_PRESENCE", "设备心跳格式无效");
  if (value.batteryPercent === undefined || value.batteryPercent === null) {
    throw apiError(400, "INVALID_BATTERY", "电量无效");
  }
  const batteryPercent = Number(value.batteryPercent);
  if (!Number.isFinite(batteryPercent) || batteryPercent < 0 || batteryPercent > 100) {
    throw apiError(400, "INVALID_BATTERY", "电量无效");
  }
  if (typeof value.isCharging !== "boolean") {
    throw apiError(400, "INVALID_PRESENCE", "充电状态无效");
  }
  const stepsRaw = Number(value.stepsToday);
  const stepsToday = Number.isFinite(stepsRaw) && stepsRaw >= 0 && stepsRaw <= 200000
    ? Math.trunc(stepsRaw) : null;
  return {
    deviceId,
    batteryPercent: Math.trunc(batteryPercent),
    isCharging: value.isCharging,
    stepsToday,
    receivedAt: now
  };
}

function parseLocation(value, deviceId, now) {
  if (!value || typeof value !== "object") throw apiError(400, "INVALID_LOCATION", "位置格式无效");
  const latitude = Number(value.latitude);
  const longitude = Number(value.longitude);
  const accuracy = Number(value.accuracy);
  const recordedAt = Number(value.recordedAt);
  if (!Number.isFinite(latitude) || latitude < -90 || latitude > 90) {
    throw apiError(400, "INVALID_LOCATION", "纬度无效");
  }
  if (!Number.isFinite(longitude) || longitude < -180 || longitude > 180) {
    throw apiError(400, "INVALID_LOCATION", "经度无效");
  }
  if (!Number.isFinite(accuracy) || accuracy < 0 || accuracy > 50_000) {
    throw apiError(400, "INVALID_LOCATION", "定位精度无效");
  }
  if (!Number.isFinite(recordedAt) || recordedAt < now - 10 * 60 * 1000 || recordedAt > now + 60 * 1000) {
    throw apiError(400, "INVALID_LOCATION_TIME", "位置时间无效");
  }
  return {
    id: typeof value.eventId === "string" && /^[a-zA-Z0-9-]{8,80}$/.test(value.eventId)
      ? value.eventId
      : randomId(),
    deviceId,
    latitude: Number(latitude.toFixed(7)),
    longitude: Number(longitude.toFixed(7)),
    accuracy: Number(accuracy.toFixed(1)),
    recordedAt: Math.trunc(recordedAt),
    receivedAt: now
  };
}

function apiError(status, code, message) {
  const error = new Error(message);
  error.status = status;
  error.code = code;
  return error;
}

function createTongpinServer(options = {}) {
  const basePath = options.basePath || "/tongpin";
  const databasePath = options.databasePath || path.resolve(__dirname, "../data/tongpin.db");
  const pairingPepper = options.pairingPepper || process.env.PAIRING_PEPPER;
  if (!pairingPepper || pairingPepper.length < 24) {
    throw new Error("PAIRING_PEPPER must contain at least 24 characters");
  }

  const db = createDatabase(databasePath);
  const sockets = new Map();
  const registrationWindows = new Map();
  const mapTileWindows = new Map();
  const mapTileCache = new Map();
  const mapTileInflight = new Map();
  let mapTileCacheBytes = 0;
  const MAP_TILE_CACHE_MAX_BYTES = 32 * 1024 * 1024;

  function pairingCodeHash(code) {
    return sha256(`${pairingPepper}:${code}`);
  }

  function authenticateHeader(header) {
    if (!header || !header.startsWith("Bearer ")) return null;
    const value = header.slice(7);
    const separator = value.indexOf(".");
    if (separator < 1) return null;
    const deviceId = value.slice(0, separator);
    const token = value.slice(separator + 1);
    const device = db.getDevice(deviceId);
    if (!device) return null;
    const supplied = Buffer.from(sha256(token), "hex");
    const expected = Buffer.from(device.token_hash, "hex");
    if (supplied.length !== expected.length || !crypto.timingSafeEqual(supplied, expected)) return null;
    db.touchDevice(deviceId, Date.now());
    return db.getDevice(deviceId);
  }

  function json(res, status, body) {
    const payload = Buffer.from(JSON.stringify(body));
    res.writeHead(status, {
      "Content-Type": "application/json; charset=utf-8",
      "Content-Length": payload.length,
      "Cache-Control": "no-store",
      "X-Content-Type-Options": "nosniff",
      "Referrer-Policy": "no-referrer"
    });
    res.end(payload);
  }

  function image(res, payload) {
    res.writeHead(200, {
      "Content-Type": "image/png",
      "Content-Length": payload.length,
      "Cache-Control": "public, max-age=86400",
      "Access-Control-Allow-Origin": "*",
      "X-Content-Type-Options": "nosniff"
    });
    res.end(payload);
  }

  async function readJson(req) {
    const chunks = [];
    let length = 0;
    for await (const chunk of req) {
      length += chunk.length;
      if (length > MAX_BODY_BYTES) throw apiError(413, "BODY_TOO_LARGE", "请求内容过大");
      chunks.push(chunk);
    }
    if (chunks.length === 0) return {};
    try {
      return JSON.parse(Buffer.concat(chunks).toString("utf8"));
    } catch {
      throw apiError(400, "INVALID_JSON", "请求格式无效");
    }
  }

  function requireAuth(req) {
    const device = authenticateHeader(req.headers.authorization);
    if (!device) throw apiError(401, "UNAUTHORIZED", "设备凭据无效");
    return device;
  }

  function sendToDevice(deviceId, payload) {
    const clients = sockets.get(deviceId);
    if (!clients) return;
    const text = JSON.stringify(payload);
    for (const socket of clients) {
      if (socket.readyState === WebSocket.OPEN) socket.send(text);
    }
  }

  function allowRegistration(ip, now) {
    const recent = (registrationWindows.get(ip) || []).filter((time) => now - time < 60_000);
    if (recent.length >= 5) return false;
    recent.push(now);
    registrationWindows.set(ip, recent);
    return true;
  }

  function allowMapTile(ip, now) {
    const recent = (mapTileWindows.get(ip) || []).filter((time) => now - time < 60_000);
    if (recent.length >= 180) return false;
    recent.push(now);
    mapTileWindows.set(ip, recent);
    return true;
  }

  function pruneRateLimitWindows(now) {
    for (const [ip, times] of registrationWindows) {
      const recent = times.filter((time) => now - time < 60_000);
      if (recent.length === 0) registrationWindows.delete(ip);
      else registrationWindows.set(ip, recent);
    }
    for (const [ip, times] of mapTileWindows) {
      const recent = times.filter((time) => now - time < 60_000);
      if (recent.length === 0) mapTileWindows.delete(ip);
      else mapTileWindows.set(ip, recent);
    }
  }

  function fetchMapTile(z, x, y) {
    return new Promise((resolve, reject) => {
      const request = https.get({
        hostname: "wprd01.is.autonavi.com",
        path: `/appmaptile?style=7&x=${x}&y=${y}&z=${z}&ltype=11`,
        headers: {
          Accept: "image/avif,image/webp,image/apng,image/png,image/*,*/*;q=0.8",
          "User-Agent": "TongpinLive/1.0 map tile relay"
        },
        timeout: 8_000
      }, (response) => {
        if (response.statusCode !== 200) {
          response.resume();
          reject(new Error(`MAP_TILE_UPSTREAM_${response.statusCode || "ERROR"}`));
          return;
        }
        const chunks = [];
        let size = 0;
        response.on("data", (chunk) => {
          size += chunk.length;
          if (size <= 512 * 1024) chunks.push(chunk);
        });
        response.on("end", () => {
          if (size > 512 * 1024) {
            reject(new Error("MAP_TILE_TOO_LARGE"));
            return;
          }
          resolve(Buffer.concat(chunks));
        });
      });
      request.on("timeout", () => request.destroy(new Error("MAP_TILE_TIMEOUT")));
      request.on("error", reject);
    });
  }

  async function proxyMapTile(z, x, y, res) {
    const key = `${z}/${x}/${y}`;
    const cached = mapTileCache.get(key);
    if (cached) {
      mapTileCache.delete(key);
      mapTileCache.set(key, cached);
      return image(res, cached);
    }
    let tileRequest = mapTileInflight.get(key);
    if (!tileRequest) {
      tileRequest = fetchMapTile(z, x, y).finally(() => mapTileInflight.delete(key));
      mapTileInflight.set(key, tileRequest);
    }
    const tile = await tileRequest;
    const previous = mapTileCache.get(key);
    if (previous) mapTileCacheBytes -= previous.length;
    mapTileCache.set(key, tile);
    mapTileCacheBytes += tile.length;
    while (mapTileCacheBytes > MAP_TILE_CACHE_MAX_BYTES && mapTileCache.size > 1) {
      const oldestKey = mapTileCache.keys().next().value;
      const oldest = mapTileCache.get(oldestKey);
      mapTileCache.delete(oldestKey);
      mapTileCacheBytes -= oldest?.length || 0;
    }
    return image(res, tile);
  }

  async function handleRequest(req, res) {
    const requestUrl = new URL(req.url, "http://localhost");
    const route = requestUrl.pathname;
    const now = Date.now();

    if (req.method === "GET" && route === `${basePath}/health`) {
      return json(res, 200, { ok: true, service: "tongpin-live", time: now });
    }

    const tilePrefix = `${basePath}/map/tiles/`;
    if (req.method === "GET" && route.startsWith(tilePrefix)) {
      const parts = route.slice(tilePrefix.length).match(/^(\d{1,2})\/(\d+)\/(\d+)\.png$/);
      const z = parts ? Number(parts[1]) : -1;
      const x = parts ? Number(parts[2]) : -1;
      const y = parts ? Number(parts[3]) : -1;
      const max = z >= 0 && z <= 19 ? 2 ** z - 1 : -1;
      const ip = String(req.headers["x-real-ip"] || req.socket.remoteAddress || "unknown");
      if (!parts || z < 0 || z > 19 || x < 0 || y < 0 || x > max || y > max) {
        throw apiError(404, "MAP_TILE_NOT_FOUND", "地图瓦片不存在");
      }
      if (!allowMapTile(ip, now)) throw apiError(429, "MAP_TILE_RATE_LIMITED", "地图请求过于频繁");
      return proxyMapTile(z, x, y, res);
    }

    if (req.method === "POST" && route === `${basePath}/api/v1/devices`) {
      const ip = String(req.headers["x-real-ip"] || req.socket.remoteAddress || "unknown");
      if (!allowRegistration(ip, now)) throw apiError(429, "RATE_LIMITED", "设备创建过于频繁");
      const body = await readJson(req);
      const name = sanitizeName(body.name);
      if (!name) throw apiError(400, "INVALID_DEVICE_NAME", "设备名称应为 1 到 24 个字符");
      const deviceId = randomId();
      const token = randomToken();
      db.createDevice({ id: deviceId, tokenHash: sha256(token), name, createdAt: now });
      return json(res, 201, { deviceId, deviceToken: token, name });
    }

    const device = requireAuth(req);

    if (req.method === "GET" && route === `${basePath}/api/v1/me`) {
      const state = db.getPairingState(device.id, now);
      return json(res, 200, {
        device: { id: device.id, name: device.name },
        pairing: state
      });
    }

    if (req.method === "PATCH" && route === `${basePath}/api/v1/me`) {
      const body = await readJson(req);
      const name = sanitizeName(body.name);
      if (!name) throw apiError(400, "INVALID_DEVICE_NAME", "设备名称应为 1 到 24 个字符");
      const updated = db.updateDeviceName(device.id, name);
      if (!updated) throw apiError(404, "DEVICE_NOT_FOUND", "设备不存在");
      const payload = { type: "device_renamed", device: { id: updated.id, name: updated.name } };
      const targetIds = new Set([updated.id, ...db.getPartnerDeviceIds(updated.id)]);
      for (const targetId of targetIds) sendToDevice(targetId, payload);
      return json(res, 200, { device: { id: updated.id, name: updated.name } });
    }

    if (req.method === "POST" && route === `${basePath}/api/v1/pairing/invitations`) {
      const body = await readJson(req);
      const kind = body.kind === "device" ? "device" : body.kind === "recovery" ? "recovery" : "couple";
      if (kind === "couple" && db.isPaired(device.id)) throw apiError(409, "DEVICE_ALREADY_PAIRED", "设备已经配对");
      if (kind === "device" && !db.canAddDevice(device.id)) throw apiError(409, "DEVICE_LIMIT_REACHED", "每个人最多绑定两台设备");
      if (kind === "recovery" && !db.isPaired(device.id)) throw apiError(409, "NOT_PAIRED", "尚未配对，无法帮对方恢复");
      let code;
      let codeHash;
      do {
        code = crypto.randomInt(0, 100_000_000).toString().padStart(8, "0");
        codeHash = pairingCodeHash(code);
      } while (db.findInvite(codeHash, now));
      const invitation = {
        id: randomId(),
        kind,
        ownerDeviceId: device.id,
        targetMemberId: kind === "recovery" ? db.getPartnerDeviceIds(device.id).length ? db.getDevice(db.getPartnerDeviceIds(device.id)[0]).member_id : null : null,
        codeHash,
        createdAt: now,
        expiresAt: now + PAIRING_TTL_MS
      };
      db.createInvite(invitation);
      return json(res, 201, {
        invitationId: invitation.id,
        kind,
        code,
        expiresAt: invitation.expiresAt
      });
    }

    if (req.method === "POST" && route === `${basePath}/api/v1/pairing/join`) {
      const body = await readJson(req);
      const code = typeof body.code === "string" ? body.code.replace(/\s/g, "") : "";
      if (!/^\d{8}$/.test(code)) throw apiError(400, "INVALID_PAIRING_CODE", "请输入 8 位配对码");
      const invite = db.findInvite(pairingCodeHash(code), now);
      if (!invite) throw apiError(404, "PAIRING_CODE_NOT_FOUND", "配对码无效或已过期");
      if (invite.kind === "device" && db.isPaired(device.id)) throw apiError(409, "DEVICE_ALREADY_PAIRED", "这台设备已经配对");
      if (invite.kind !== "device" && db.isPaired(device.id)) throw apiError(409, "DEVICE_ALREADY_PAIRED", "设备已经配对");
      let owner;
      try {
        owner = db.joinInvite(invite.id, device.id);
      } catch (error) {
        throw mapDatabaseError(error);
      }
      for (const ownerDeviceId of db.getMemberDeviceIds(owner.member_id)) {
        sendToDevice(ownerDeviceId, {
          type: "pair_request",
          invitationId: invite.id,
          kind: invite.kind,
          device: { id: device.id, name: device.name }
        });
      }
      return json(res, 200, {
        state: "pending",
        kind: invite.kind,
        invitationId: invite.id,
        ownerDevice: { id: owner.id, name: owner.name }
      });
    }

    if (req.method === "POST" && route === `${basePath}/api/v1/pairing/respond`) {
      const body = await readJson(req);
      if (typeof body.invitationId !== "string" || typeof body.approved !== "boolean") {
        throw apiError(400, "INVALID_PAIRING_RESPONSE", "配对确认格式无效");
      }
      let result;
      try {
        result = db.respondToInvite(body.invitationId, device.id, body.approved);
      } catch (error) {
        throw mapDatabaseError(error);
      }
      const payload = result.approved ? { type: "paired" } : { type: "pair_rejected" };
      const targetIds = new Set([
        ...(result.ownerDeviceIds || [result.owner.id]),
        ...(result.joiningDeviceIds || [result.joining.id])
      ]);
      for (const targetId of targetIds) {
        sendToDevice(targetId, payload);
      }
      return json(res, 200, { state: result.approved ? "paired" : "rejected" });
    }

    if (req.method === "POST" && route === `${basePath}/api/v1/pairing/cancel`) {
      await readJson(req);
      const result = db.cancelInvite(device.id, now);
      for (const affectedDeviceId of result.affectedDeviceIds) {
        if (affectedDeviceId !== device.id) sendToDevice(affectedDeviceId, { type: "pair_cancelled" });
      }
      return json(res, 200, { state: "cancelled", cancelled: result.cancelled });
    }

    if (req.method === "POST" && route === `${basePath}/api/v1/recovery/code`) {
      await readJson(req);
      const raw = crypto.randomBytes(10).toString("hex").toUpperCase();
      const code = raw.replace(/(.{4})/g, "$1-").replace(/-$/, "");
      db.setRecoveryCode(device.id, pairingCodeHash(raw), now);
      return json(res, 201, { code });
    }

    if (req.method === "POST" && route === `${basePath}/api/v1/recovery/claim`) {
      const body = await readJson(req);
      const raw = typeof body.code === "string" ? body.code.replace(/[^0-9a-fA-F]/g, "").toUpperCase() : "";
      if (!/^[0-9A-F]{20}$/.test(raw)) throw apiError(400, "INVALID_RECOVERY_CODE", "恢复码格式无效");
      let result;
      try {
        result = db.claimRecoveryCode(device.id, pairingCodeHash(raw));
      } catch (error) {
        if (error.message === "RECOVERY_CODE_NOT_FOUND") throw apiError(404, "RECOVERY_CODE_NOT_FOUND", "恢复码无效或已被使用");
        throw mapDatabaseError(error);
      }
      if (result.partnerMemberId) {
        for (const partnerDeviceId of db.getMemberDeviceIds(result.partnerMemberId)) {
          sendToDevice(partnerDeviceId, { type: "paired" });
        }
      }
      return json(res, 200, { state: "recovered", paired: Boolean(result.partnerMemberId) });
    }

    if (req.method === "GET" && route === `${basePath}/api/v1/pairing`) {
      return json(res, 200, db.getPairingState(device.id, now));
    }

    if (req.method === "GET" && route === `${basePath}/api/v1/feed`) {
      const requested = Number(requestUrl.searchParams.get("limit") || 50);
      const limit = Math.max(1, Math.min(200, Number.isFinite(requested) ? Math.trunc(requested) : 50));
      const scope = requestUrl.searchParams.get("scope") === "self" ? "self" : "partner";
      const feed = scope === "self" ? db.getOwnFeed(device.id, limit) : db.getPartnerFeed(device.id, limit);
      return json(res, 200, {
        partner: feed.partner || null,
        status: toPublicStatus(feed.status),
        devices: (feed.devices || []).map(toPublicDeviceStatus),
        events: feed.events.map(toPublicStatus)
      });
    }

    if (req.method === "GET" && route === `${basePath}/api/v1/location`) {
      const requested = Number(requestUrl.searchParams.get("limit") || 200);
      const limit = Math.max(1, Math.min(1000, Number.isFinite(requested) ? Math.trunc(requested) : 200));
      const scope = requestUrl.searchParams.get("scope") === "self" ? "self" : "partner";
      const feed = scope === "self" ? db.getOwnLocationFeed(device.id, limit) : db.getPartnerLocationFeed(device.id, limit);
      return json(res, 200, {
        partner: feed.partner || null,
        current: toPublicLocation(feed.current),
        points: feed.points.map(toPublicLocation)
      });
    }

    if (req.method === "POST" && route === `${basePath}/api/v1/unpair`) {
      const affectedDeviceIds = db.unpair(device.id);
      for (const affectedDeviceId of affectedDeviceIds) sendToDevice(affectedDeviceId, { type: "unpaired" });
      return json(res, 200, { state: "unpaired" });
    }

    throw apiError(404, "NOT_FOUND", "接口不存在");
  }

  function mapDatabaseError(error) {
    switch (error && error.message) {
      case "DEVICE_ALREADY_PAIRED":
        return apiError(409, "DEVICE_ALREADY_PAIRED", "设备已经配对");
      case "CANNOT_PAIR_SELF":
        return apiError(409, "CANNOT_PAIR_SELF", "不能与自己的设备配对");
      case "PAIRING_CODE_UNAVAILABLE":
      case "PAIRING_REQUEST_UNAVAILABLE":
        return apiError(409, error.message, "配对请求已经失效");
      case "DEVICE_LIMIT_REACHED":
        return apiError(409, "DEVICE_LIMIT_REACHED", "每个人最多绑定两台设备");
      default:
        return error;
    }
  }

  const server = http.createServer((req, res) => {
    handleRequest(req, res).catch((error) => {
      const status = Number.isInteger(error.status) ? error.status : 500;
      const code = error.code || "INTERNAL_ERROR";
      if (status >= 500) console.error(JSON.stringify({ level: "error", code, message: error.message }));
      if (!res.headersSent) json(res, status, { error: { code, message: status >= 500 ? "服务器内部错误" : error.message } });
      else res.end();
    });
  });

  const wss = new WebSocketServer({ noServer: true, maxPayload: MAX_BODY_BYTES });

  server.on("upgrade", (req, socket, head) => {
    const requestUrl = new URL(req.url, "http://localhost");
    if (requestUrl.pathname !== `${basePath}/ws`) {
      socket.destroy();
      return;
    }
    const device = authenticateHeader(req.headers.authorization);
    if (!device) {
      socket.write("HTTP/1.1 401 Unauthorized\r\nConnection: close\r\n\r\n");
      socket.destroy();
      return;
    }
    wss.handleUpgrade(req, socket, head, (webSocket) => {
      webSocket.deviceId = device.id;
      wss.emit("connection", webSocket);
    });
  });

  wss.on("connection", (socket) => {
    const deviceId = socket.deviceId;
    const deviceSockets = sockets.get(deviceId) || new Set();
    deviceSockets.add(socket);
    sockets.set(deviceId, deviceSockets);
    socket.isAlive = true;

    const pairing = db.getPairingState(deviceId, Date.now());
    socket.send(JSON.stringify({ type: "connected", pairing }));
    const feed = db.getPartnerFeed(deviceId, 50);
    if (feed.partner) {
      socket.send(JSON.stringify({
        type: "feed_snapshot",
        partner: feed.partner,
        status: toPublicStatus(feed.status),
        devices: (feed.devices || []).map(toPublicDeviceStatus),
        events: feed.events.map(toPublicStatus)
      }));
      const location = db.getPartnerLocationFeed(deviceId, 200);
      socket.send(JSON.stringify({
        type: "location_snapshot",
        partner: location.partner,
        current: toPublicLocation(location.current),
        points: location.points.map(toPublicLocation)
      }));
    }

    socket.on("pong", () => {
      socket.isAlive = true;
      db.touchDevice(deviceId, Date.now());
    });

    socket.on("message", (buffer) => {
      try {
        const message = JSON.parse(buffer.toString("utf8"));
        const device = db.getDevice(deviceId);
        const messageId = typeof message.messageId === "string" && /^[a-zA-Z0-9-]{8,80}$/.test(message.messageId)
          ? message.messageId
          : null;
        if (!device || !db.isPaired(deviceId)) throw apiError(409, "NOT_PAIRED", "设备尚未配对");
        if (message.type === "status") {
          const status = parseStatus(message.status, deviceId, Date.now());
          db.recordStatus(status);
          db.touchDevice(deviceId, status.receivedAt);
          const latestDevice = db.getDeviceFeedStatus(deviceId);
          const statusPayload = { type: "partner_status", status: toPublicStatus({
            id: status.id,
            device_id: status.deviceId,
            device_name: device.name,
            kind: status.kind,
            package_name: status.packageName,
            app_name: status.appName,
            started_at: status.startedAt,
            received_at: status.receivedAt,
            screen_state: status.screenState,
            battery_percent: status.batteryPercent,
            is_charging: status.isCharging
          }), device: toPublicDeviceStatus(latestDevice) };
          for (const targetId of db.getPartnerDeviceIds(deviceId)) sendToDevice(targetId, statusPayload);
          socket.send(JSON.stringify({ type: "status_ack", messageId, eventId: status.id, receivedAt: status.receivedAt }));
        } else if (message.type === "location") {
          const location = parseLocation(message.location, deviceId, Date.now());
          db.recordLocation(location);
          db.touchDevice(deviceId, location.receivedAt);
          const latestDevice = db.getDeviceFeedStatus(deviceId);
          const locationPayload = { type: "partner_location", location: toPublicLocation({
            id: location.id,
            device_id: location.deviceId,
            device_name: latestDevice?.name || null,
            latitude: location.latitude,
            longitude: location.longitude,
            accuracy: location.accuracy,
            recorded_at: location.recordedAt,
            received_at: location.receivedAt
          }), device: toPublicDeviceStatus(latestDevice) };
          for (const targetId of db.getPartnerDeviceIds(deviceId)) sendToDevice(targetId, locationPayload);
          socket.send(JSON.stringify({ type: "location_ack", messageId, eventId: location.id, receivedAt: location.receivedAt }));
        } else if (message.type === "presence") {
          const presence = parsePresence(message.presence, deviceId, Date.now());
          db.recordPresence(presence);
          db.touchDevice(deviceId, presence.receivedAt);
          const latestDevice = db.getDeviceFeedStatus(deviceId);
          const presencePayload = { type: "partner_presence", device: toPublicDeviceStatus(latestDevice) };
          for (const targetId of db.getPartnerDeviceIds(deviceId)) sendToDevice(targetId, presencePayload);
          socket.send(JSON.stringify({ type: "presence_ack", messageId, receivedAt: presence.receivedAt }));
        } else if (message.type === "request_location") {
          const requestId = messageId || randomId();
          for (const targetId of db.getPartnerDeviceIds(deviceId)) {
            sendToDevice(targetId, { type: "location_requested", requestId });
          }
          socket.send(JSON.stringify({ type: "request_location_ack", messageId: requestId, receivedAt: Date.now() }));
        } else {
          throw apiError(400, "UNSUPPORTED_MESSAGE", "不支持的消息类型");
        }
      } catch (error) {
        socket.send(JSON.stringify({
          type: "error",
          code: error.code || "INVALID_MESSAGE",
          message: error.status && error.status < 500 ? error.message : "消息处理失败"
        }));
      }
    });

    socket.on("close", () => {
      const clients = sockets.get(deviceId);
      if (!clients) return;
      clients.delete(socket);
      if (clients.size === 0) sockets.delete(deviceId);
    });
  });

  const heartbeat = setInterval(() => {
    for (const socket of wss.clients) {
      if (!socket.isAlive) {
        socket.terminate();
        continue;
      }
      socket.isAlive = false;
      socket.ping();
    }
  }, 60_000);
  heartbeat.unref();

  const cleanup = setInterval(() => {
    const now = Date.now();
    pruneRateLimitWindows(now);
    db.expireInvites(now);
    db.deleteOldEvents(now - EVENT_RETENTION_MS);
    db.deleteOldLocations(now - EVENT_RETENTION_MS);
  }, 60 * 60 * 1000);
  cleanup.unref();
  db.deleteOldEvents(Date.now() - EVENT_RETENTION_MS);
  db.deleteOldLocations(Date.now() - EVENT_RETENTION_MS);

  return {
    server,
    listen(port, host = "127.0.0.1") {
      return new Promise((resolve, reject) => {
        server.once("error", reject);
        server.listen(port, host, () => {
          server.removeListener("error", reject);
          resolve(server.address());
        });
      });
    },
    async close() {
      clearInterval(heartbeat);
      clearInterval(cleanup);
      for (const socket of wss.clients) socket.terminate();
      await new Promise((resolve) => server.close(resolve));
      db.close();
    }
  };
}

module.exports = { createTongpinServer };
