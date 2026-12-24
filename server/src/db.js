const fs = require("fs");
const path = require("path");
const { spawnSync } = require("child_process");

function clone(value) {
  return value ? { ...value } : value;
}

const COLLECTIONS = ["devices", "invitations", "statuses", "presence", "locations", "events", "location_events", "recovery_codes"];

function emptyState() {
  return {
    devices: {},
    invitations: {},
    statuses: {},
    presence: {},
    events: [],
    locations: {},
    location_events: [],
    recovery_codes: {}
  };
}

function normalizeState(parsed) {
  return {
    devices: parsed.devices && typeof parsed.devices === "object" ? parsed.devices : {},
    invitations: parsed.invitations && typeof parsed.invitations === "object" ? parsed.invitations : {},
    statuses: parsed.statuses && typeof parsed.statuses === "object" ? parsed.statuses : {},
    presence: parsed.presence && typeof parsed.presence === "object" ? parsed.presence : {},
    events: Array.isArray(parsed.events) ? parsed.events : [],
    locations: parsed.locations && typeof parsed.locations === "object" ? parsed.locations : {},
    location_events: Array.isArray(parsed.location_events) ? parsed.location_events : [],
    recovery_codes: parsed.recovery_codes && typeof parsed.recovery_codes === "object" ? parsed.recovery_codes : {}
  };
}

function recordKey(collection, row, index) {
  if (collection === "events" || collection === "location_events") {
    return `${row.device_id || "unknown"}:${row.id || index}`;
  }
  return null;
}

function stateRecords(state) {
  const records = new Map();
  for (const collection of COLLECTIONS) {
    const values = state[collection];
    const rows = new Map();
    if (Array.isArray(values)) {
      values.forEach((row, index) => rows.set(recordKey(collection, row, index), JSON.stringify(row)));
    } else {
      Object.entries(values).forEach(([key, row]) => rows.set(key, JSON.stringify(row)));
    }
    records.set(collection, rows);
  }
  return records;
}

function sqlString(value) {
  return `'${String(value).replace(/'/g, "''")}'`;
}

function runSqlite(databasePath, sql, output = false) {
  const args = ["-batch"];
  if (output) args.push("-noheader", "-separator", "\t");
  args.push(databasePath);
  const result = spawnSync("sqlite3", args, {
    input: sql,
    encoding: "utf8",
    maxBuffer: 32 * 1024 * 1024,
    windowsHide: true
  });
  if (result.error) throw new Error(`Cannot run sqlite3: ${result.error.message}`);
  if (result.status !== 0) throw new Error(`SQLite error: ${(result.stderr || result.stdout || "unknown error").trim()}`);
  return result.stdout || "";
}

function loadSqlite(databasePath) {
  runSqlite(databasePath, [
    "PRAGMA journal_mode=WAL;",
    "PRAGMA synchronous=NORMAL;",
    "PRAGMA busy_timeout=5000;",
    "CREATE TABLE IF NOT EXISTS records (",
    "  collection TEXT NOT NULL,",
    "  record_key TEXT NOT NULL,",
    "  payload BLOB NOT NULL,",
    "  PRIMARY KEY (collection, record_key)",
    ");"
  ].join("\n"));
  const output = runSqlite(
    databasePath,
    "SELECT collection, record_key, hex(payload) FROM records ORDER BY collection, record_key;",
    true
  );
  const state = emptyState();
  for (const line of output.split(/\r?\n/)) {
    if (!line) continue;
    const [collection, key, payloadHex] = line.split("\t");
    if (!COLLECTIONS.includes(collection) || !payloadHex) continue;
    const row = JSON.parse(Buffer.from(payloadHex, "hex").toString("utf8"));
    if (Array.isArray(state[collection])) state[collection].push(row);
    else state[collection][key] = row;
  }
  return state;
}

function createDatabase(databasePath) {
  fs.mkdirSync(path.dirname(databasePath), { recursive: true });
  const useSqlite = path.extname(databasePath).toLowerCase() === ".sqlite";
  const databaseExisted = fs.existsSync(databasePath);
  let state = emptyState();

  if (useSqlite) {
    try {
      state = loadSqlite(databasePath);
      const legacyPath = path.join(path.dirname(databasePath), "tongpin.json");
      const isEmpty = Object.values(state).every((value) => Array.isArray(value) ? value.length === 0 : Object.keys(value).length === 0);
      if (isEmpty && fs.existsSync(legacyPath)) {
        state = normalizeState(JSON.parse(fs.readFileSync(legacyPath, "utf8")));
      }
    } catch (error) {
      throw new Error(`Cannot read database ${databasePath}: ${error.message}`);
    }
  } else if (databaseExisted) {
    try {
      state = normalizeState(JSON.parse(fs.readFileSync(databasePath, "utf8")));
    } catch (error) {
      throw new Error(`Cannot read database ${databasePath}: ${error.message}`);
    }
  }

  for (const [id, device] of Object.entries(state.devices)) {
    device.id = device.id || id;
    device.member_id = device.member_id || device.id;
    device.primary_device_id = device.primary_device_id || device.id;
    if (!("partner_member_id" in device)) device.partner_member_id = null;
    if (!device.partner_member_id && device.partner_id) {
      device.partner_member_id = state.devices[device.partner_id]?.member_id || device.partner_id;
    }
  }
  // Normalize presence records written by the early prototype so existing
  // paired devices keep showing their latest battery value after an upgrade.
  for (const presence of Object.values(state.presence)) {
    if (!Number.isFinite(presence.battery_percent) && Number.isFinite(presence.batteryPercent)) {
      presence.battery_percent = presence.batteryPercent;
    }
    if (typeof presence.is_charging !== "boolean" && typeof presence.isCharging === "boolean") {
      presence.is_charging = presence.isCharging;
    }
    if (!Number.isFinite(presence.received_at) && Number.isFinite(presence.receivedAt)) {
      presence.received_at = presence.receivedAt;
    }
  }
  for (const device of Object.values(state.devices)) {
    const partnerPrimary = primaryDevice(device.partner_member_id);
    if (partnerPrimary) device.partner_id = partnerPrimary.id;
  }

  let writing = false;
  let persistedRecords = useSqlite ? stateRecords(emptyState()) : null;
  function persist() {
    if (writing) throw new Error("DATABASE_WRITE_CONFLICT");
    writing = true;
    try {
      if (useSqlite) {
        const nextRecords = stateRecords(state);
        const statements = ["PRAGMA busy_timeout=5000;", "BEGIN IMMEDIATE;"];
        for (const collection of COLLECTIONS) {
          const before = persistedRecords.get(collection) || new Map();
          const after = nextRecords.get(collection) || new Map();
          for (const [key, payload] of after) {
            if (before.get(key) === payload) continue;
            statements.push(
              `INSERT OR REPLACE INTO records(collection, record_key, payload) VALUES (${sqlString(collection)}, ${sqlString(key)}, CAST(${sqlString(payload)} AS BLOB));`
            );
          }
          for (const key of before.keys()) {
            if (!after.has(key)) {
              statements.push(`DELETE FROM records WHERE collection=${sqlString(collection)} AND record_key=${sqlString(key)};`);
            }
          }
        }
        statements.push("COMMIT;");
        if (statements.length > 3) runSqlite(databasePath, statements.join("\n"));
        persistedRecords = nextRecords;
        runCatchingChmod(databasePath);
      } else {
        const temporaryPath = `${databasePath}.tmp`;
        try {
          fs.writeFileSync(temporaryPath, JSON.stringify(state), { encoding: "utf8", mode: 0o600 });
          fs.renameSync(temporaryPath, databasePath);
        } finally {
          if (fs.existsSync(temporaryPath)) fs.unlinkSync(temporaryPath);
        }
      }
    } finally {
      writing = false;
    }
  }

  function runCatchingChmod(filePath) {
    try { fs.chmodSync(filePath, 0o600); } catch (_) { /* Windows and restricted filesystems may not support chmod. */ }
  }

  if (useSqlite) persist();

  function getDeviceInternal(id) {
    return state.devices[id] || null;
  }

  function getInviteInternal(id) {
    return state.invitations[id] || null;
  }

  function memberDeviceIds(memberId) {
    return Object.values(state.devices)
      .filter((device) => device.member_id === memberId)
      .sort((a, b) => a.created_at - b.created_at)
      .map((device) => device.id);
  }

  function primaryDevice(memberId) {
    if (!memberId) return null;
    const devices = Object.values(state.devices).filter((device) => device.member_id === memberId);
    return devices.find((device) => device.primary_device_id === device.id) || devices.sort((a, b) => a.created_at - b.created_at)[0] || null;
  }

  function partnerMemberId(device) {
    if (!device) return null;
    if (device.partner_member_id) return device.partner_member_id;
    if (device.partner_id) return getDeviceInternal(device.partner_id)?.member_id || null;
    return null;
  }

  function setPartnerLinks(firstMemberId, secondMemberId) {
    const firstPrimary = primaryDevice(firstMemberId);
    const secondPrimary = primaryDevice(secondMemberId);
    for (const device of Object.values(state.devices)) {
      if (device.member_id === firstMemberId) {
        device.partner_member_id = secondMemberId;
        device.partner_id = secondPrimary?.id || null;
      }
      if (device.member_id === secondMemberId) {
        device.partner_member_id = firstMemberId;
        device.partner_id = firstPrimary?.id || null;
      }
    }
  }

  function clearPartnerLinks(firstMemberId, secondMemberId) {
    for (const device of Object.values(state.devices)) {
      if (device.member_id === firstMemberId || device.member_id === secondMemberId) {
        device.partner_member_id = null;
        device.partner_id = null;
      }
    }
  }

  function expireInvites(now) {
    let changed = false;
    for (const invite of Object.values(state.invitations)) {
      if (["waiting", "pending"].includes(invite.state) && invite.expires_at <= now) {
        invite.state = "expired";
        changed = true;
      }
    }
    if (changed) persist();
  }

  // Bind a fresh device to an existing member identity (reinstall
  // recovery). Other devices of that member are revoked: their tokens stop
  // working, which is the point when the old install is gone or lost.
  function reclaimMember(memberId, joining, partnerMember) {
    for (const device of Object.values(state.devices)) {
      if (device.member_id === memberId && device.id !== joining.id) {
        delete state.devices[device.id];
        delete state.statuses[device.id];
        delete state.presence[device.id];
        delete state.locations[device.id];
      }
    }
    joining.member_id = memberId;
    joining.primary_device_id = joining.id;
    joining.partner_member_id = partnerMember || null;
    joining.partner_id = null;
    if (partnerMember) setPartnerLinks(memberId, partnerMember);
  }

  return {
    createDevice(device) {
      state.devices[device.id] = {
        id: device.id,
        token_hash: device.tokenHash,
        name: device.name,
        member_id: device.id,
        primary_device_id: device.id,
        partner_member_id: null,
        partner_id: null,
        created_at: device.createdAt,
        last_seen_at: device.createdAt
      };
      persist();
    },
    getDevice(id) {
      return clone(getDeviceInternal(id));
    },
    updateDeviceName(id, name) {
      const device = getDeviceInternal(id);
      if (!device) return null;
      device.name = name;
      persist();
      return clone(device);
    },
    touchDevice(id, now) {
      const device = getDeviceInternal(id);
      if (!device) return;
      if (Number.isFinite(device.last_seen_at) && now - device.last_seen_at < 15_000) return;
      device.last_seen_at = now;
      persist();
    },
    isPaired(id) {
      return Boolean(partnerMemberId(getDeviceInternal(id)));
    },
    canAddDevice(id) {
      const device = getDeviceInternal(id);
      return Boolean(device && memberDeviceIds(device.member_id).length < 2);
    },
    getMemberDeviceIds(memberId) {
      return memberDeviceIds(memberId);
    },
    getPartnerDeviceIds(deviceId) {
      const device = getDeviceInternal(deviceId);
      const memberId = partnerMemberId(device);
      return memberId ? memberDeviceIds(memberId) : [];
    },
    getDeviceFeedStatus(deviceId) {
      const device = getDeviceInternal(deviceId);
      if (!device) return null;
      const memberIds = memberDeviceIds(device.member_id);
      const latestLocation = state.location_events
        .filter((location) => memberIds.includes(location.device_id))
        .sort((a, b) => b.recorded_at - a.recorded_at)[0] || null;
      return {
        id: device.id,
        name: device.name,
        lastSeenAt: device.last_seen_at,
        status: clone(state.statuses[device.id]),
        presence: clone(state.presence[device.id]),
        location: clone(state.locations[device.id]),
        isLocationSource: latestLocation?.device_id === device.id
      };
    },
    expireInvites,
    createInvite(invite) {
      for (const existing of Object.values(state.invitations)) {
        if (existing.owner_device_id === invite.ownerDeviceId && existing.state === "waiting") existing.state = "expired";
      }
      state.invitations[invite.id] = {
        id: invite.id,
        kind: invite.kind || "couple",
        owner_device_id: invite.ownerDeviceId,
        target_member_id: invite.targetMemberId || null,
        joining_device_id: null,
        code_hash: invite.codeHash,
        state: "waiting",
        created_at: invite.createdAt,
        expires_at: invite.expiresAt
      };
      persist();
    },
    findInvite(codeHash, now) {
      return Object.values(state.invitations).find((invite) =>
        invite.code_hash === codeHash && invite.state === "waiting" && invite.expires_at > now
      ) || null;
    },
    joinInvite(inviteId, joiningDeviceId) {
      const invite = getInviteInternal(inviteId);
      const owner = invite && getDeviceInternal(invite.owner_device_id);
      const joining = getDeviceInternal(joiningDeviceId);
      if (!invite || invite.state !== "waiting") throw new Error("PAIRING_CODE_UNAVAILABLE");
      if (!owner || !joining || owner.id === joining.id) throw new Error("PAIRING_CODE_UNAVAILABLE");
      if (invite.kind === "device") {
        if (!partnerMemberId(owner) || partnerMemberId(joining) || memberDeviceIds(owner.member_id).length >= 2) {
          throw new Error("DEVICE_ALREADY_PAIRED");
        }
      } else if (invite.kind === "recovery") {
        // Partner-assisted recovery: the owner is the still-paired partner,
        // the joining device reclaims the owner's partner member identity.
        if (!partnerMemberId(owner) || partnerMemberId(joining) || invite.target_member_id !== partnerMemberId(owner)) {
          throw new Error("DEVICE_ALREADY_PAIRED");
        }
      } else if (partnerMemberId(owner) || partnerMemberId(joining)) {
        throw new Error("DEVICE_ALREADY_PAIRED");
      }
      invite.joining_device_id = joiningDeviceId;
      invite.state = "pending";
      persist();
      return clone(owner);
    },
    respondToInvite(inviteId, ownerDeviceId, approved) {
      const invite = getInviteInternal(inviteId);
      const authDevice = getDeviceInternal(ownerDeviceId);
      const owner = invite && getDeviceInternal(invite.owner_device_id);
      const joining = invite && getDeviceInternal(invite.joining_device_id);
      if (!invite || !authDevice || !owner || authDevice.member_id !== owner.member_id || invite.state !== "pending") {
        throw new Error("PAIRING_REQUEST_UNAVAILABLE");
      }
      if (!joining) throw new Error("PAIRING_REQUEST_UNAVAILABLE");
      if (!approved) {
        invite.state = "rejected";
        persist();
        return { approved: false, kind: invite.kind, owner: clone(owner), joining: clone(joining) };
      }
      if (invite.kind === "recovery") {
        if (partnerMemberId(joining) || invite.target_member_id !== partnerMemberId(owner)) {
          throw new Error("DEVICE_ALREADY_PAIRED");
        }
        reclaimMember(invite.target_member_id, joining, owner.member_id);
      } else if (invite.kind === "device") {
        if (partnerMemberId(joining) || memberDeviceIds(owner.member_id).length >= 2) {
          throw new Error("DEVICE_ALREADY_PAIRED");
        }
        joining.member_id = owner.member_id;
        joining.primary_device_id = owner.primary_device_id;
        joining.partner_member_id = partnerMemberId(owner);
        joining.partner_id = owner.partner_id;
      } else {
        if (partnerMemberId(owner) || partnerMemberId(joining)) throw new Error("DEVICE_ALREADY_PAIRED");
        setPartnerLinks(owner.member_id, joining.member_id);
      }
      invite.state = "approved";
      persist();
      const partner = primaryDevice(partnerMemberId(getDeviceInternal(owner.id)));
      const ownerDevices = memberDeviceIds(owner.member_id);
      const joiningDevices = memberDeviceIds(joining.member_id);
      return {
        approved: true,
        kind: invite.kind,
        owner: clone(owner),
        joining: clone(joining),
        ownerDeviceIds: ownerDevices,
        joiningDeviceIds: joiningDevices,
        partner: partner ? { id: partner.id, name: partner.name } : null
      };
    },
    cancelInvite(deviceId, now) {
      expireInvites(now);
      const device = getDeviceInternal(deviceId);
      if (!device) return { cancelled: 0, affectedDeviceIds: [] };
      const affected = new Set();
      let cancelled = 0;
      for (const invite of Object.values(state.invitations)) {
        if (!["waiting", "pending"].includes(invite.state)) continue;
        const owner = getDeviceInternal(invite.owner_device_id);
        const isOwnerSide = owner && owner.member_id === device.member_id;
        const isJoiningSide = invite.joining_device_id === deviceId;
        if (!isOwnerSide && !isJoiningSide) continue;
        invite.state = "cancelled";
        cancelled += 1;
        if (owner) {
          for (const memberDeviceId of memberDeviceIds(owner.member_id)) affected.add(memberDeviceId);
        }
        if (invite.joining_device_id) affected.add(invite.joining_device_id);
      }
      if (cancelled > 0) persist();
      return { cancelled, affectedDeviceIds: [...affected] };
    },
    setRecoveryCode(deviceId, codeHash, now) {
      const device = getDeviceInternal(deviceId);
      if (!device) return false;
      state.recovery_codes[device.member_id] = { code_hash: codeHash, created_at: now };
      persist();
      return true;
    },
    hasRecoveryCode(deviceId) {
      const device = getDeviceInternal(deviceId);
      return Boolean(device && state.recovery_codes[device.member_id]);
    },
    claimRecoveryCode(deviceId, codeHash) {
      const joining = getDeviceInternal(deviceId);
      if (!joining || partnerMemberId(joining)) throw new Error("DEVICE_ALREADY_PAIRED");
      const entry = Object.entries(state.recovery_codes).find(([, v]) => v.code_hash === codeHash);
      if (!entry) throw new Error("RECOVERY_CODE_NOT_FOUND");
      const [memberId] = entry;
      if (memberId === joining.member_id) throw new Error("RECOVERY_CODE_NOT_FOUND");
      // Partner link is stored on the member's existing devices; recover it
      // before reclaiming (which deletes those devices).
      const existing = Object.values(state.devices).find((d) => d.member_id === memberId);
      const partnerMember = existing ? partnerMemberId(existing) : null;
      reclaimMember(memberId, joining, partnerMember);
      // One-time use: the code that was just used no longer works.
      delete state.recovery_codes[memberId];
      persist();
      return { memberId, partnerMemberId: partnerMember };
    },
    getPairingState(deviceId, now) {
      expireInvites(now);
      const device = getDeviceInternal(deviceId);
      if (!device) return null;
      const partner = primaryDevice(partnerMemberId(device));
      if (partner) {
        const pendingDeviceInvite = Object.values(state.invitations)
          .filter((invite) => {
            const owner = getDeviceInternal(invite.owner_device_id);
            return ["device", "recovery"].includes(invite.kind) && owner?.member_id === device.member_id && invite.state === "pending";
          })
          .sort((a, b) => b.created_at - a.created_at)[0];
        const pendingDevice = pendingDeviceInvite?.joining_device_id
          ? getDeviceInternal(pendingDeviceInvite.joining_device_id)
          : null;
        return {
          state: "paired",
          partner: { id: partner.id, name: partner.name, lastSeenAt: Math.max(...memberDeviceIds(partner.member_id).map((id) => getDeviceInternal(id).last_seen_at)) },
          memberDeviceCount: memberDeviceIds(device.member_id).length,
          canAddDevice: memberDeviceIds(device.member_id).length < 2,
          pendingDeviceRequest: pendingDeviceInvite && pendingDevice
            ? { invitationId: pendingDeviceInvite.id, kind: pendingDeviceInvite.kind, device: { id: pendingDevice.id, name: pendingDevice.name } }
            : null
        };
      }
      const owned = Object.values(state.invitations)
        .filter((invite) => {
          const owner = getDeviceInternal(invite.owner_device_id);
          return owner?.member_id === device.member_id && ["waiting", "pending"].includes(invite.state);
        })
        .sort((a, b) => b.created_at - a.created_at)[0];
      if (owned) {
        const joining = owned.joining_device_id ? getDeviceInternal(owned.joining_device_id) : null;
        return {
          state: owned.state,
          role: "owner",
          invitationKind: owned.kind,
          invitationId: owned.id,
          expiresAt: owned.expires_at,
          joiningDevice: joining ? { id: joining.id, name: joining.name } : null
        };
      }
      const joined = Object.values(state.invitations)
        .filter((invite) => invite.joining_device_id === deviceId && invite.state === "pending")
        .sort((a, b) => b.created_at - a.created_at)[0];
      if (joined) {
        const owner = getDeviceInternal(joined.owner_device_id);
        return {
          state: joined.state,
          role: "joiner",
          invitationKind: joined.kind,
          invitationId: joined.id,
          expiresAt: joined.expires_at,
          ownerDevice: owner ? { id: owner.id, name: owner.name } : null
        };
      }
      return { state: "unpaired" };
    },
    getPartnerFeed(deviceId, limit) {
      const ids = this.getPartnerDeviceIds(deviceId);
      if (ids.length === 0) return { partner: null, status: null, events: [] };
      const partner = primaryDevice(getDeviceInternal(deviceId)?.partner_member_id);
      const statuses = ids.map((id) => state.statuses[id]).filter(Boolean).sort((a, b) => b.received_at - a.received_at);
      const locations = state.location_events.filter((location) => ids.includes(location.device_id));
      const latestLocation = locations.sort((a, b) => b.recorded_at - a.recorded_at)[0] || null;
      const attachDeviceName = (row) => {
        if (!row) return row;
        const device = getDeviceInternal(row.device_id);
        return { ...row, device_name: device?.name || row.device_name || null };
      };
      return {
        partner: partner ? { id: partner.id, name: partner.name, lastSeenAt: Math.max(...ids.map((id) => getDeviceInternal(id).last_seen_at)) } : null,
        devices: ids.map((id) => {
          const device = getDeviceInternal(id);
          return {
            id: device.id,
            name: device.name,
            lastSeenAt: device.last_seen_at,
            status: clone(state.statuses[id]),
            presence: clone(state.presence[id]),
            location: clone(state.locations[id]),
            isLocationSource: latestLocation?.device_id === id
          };
        }),
        status: clone(attachDeviceName(statuses[0])),
        events: state.events
          .filter((event) => ids.includes(event.device_id))
          .sort((a, b) => b.received_at - a.received_at)
          .slice(0, limit)
          .map(attachDeviceName)
          .map(clone)
      };
    },
    getOwnFeed(deviceId, limit) {
      const device = getDeviceInternal(deviceId);
      if (!device) return { events: [] };
      const ids = memberDeviceIds(device.member_id);
      const attachDeviceName = (row) => row ? {
        ...row,
        device_name: getDeviceInternal(row.device_id)?.name || row.device_name || null
      } : row;
      return {
        events: state.events
          .filter((event) => ids.includes(event.device_id))
          .sort((a, b) => b.received_at - a.received_at)
          .slice(0, limit)
          .map(attachDeviceName)
          .map(clone)
      };
    },
    getOwnLocationFeed(deviceId, limit) {
      const device = getDeviceInternal(deviceId);
      if (!device) return { partner: null, current: null, points: [] };
      const ids = memberDeviceIds(device.member_id);
      const points = state.location_events.filter((point) => ids.includes(point.device_id)).sort((a, b) => b.recorded_at - a.recorded_at);
      const attachDeviceName = (point) => point ? {
        ...point,
        device_name: getDeviceInternal(point.device_id)?.name || point.device_name || null
      } : null;
      return {
        partner: null,
        current: clone(attachDeviceName(points[0])),
        points: points.slice(0, limit).map(attachDeviceName).map(clone)
      };
    },
    getPartnerLocationFeed(deviceId, limit) {
      const ids = this.getPartnerDeviceIds(deviceId);
      if (ids.length === 0) return { partner: null, current: null, points: [] };
      const partner = primaryDevice(getDeviceInternal(deviceId)?.partner_member_id);
      const points = state.location_events.filter((point) => ids.includes(point.device_id)).sort((a, b) => b.recorded_at - a.recorded_at);
      const attachDeviceName = (point) => point ? {
        ...point,
        device_name: getDeviceInternal(point.device_id)?.name || point.device_name || null
      } : null;
      return {
        partner: partner ? { id: partner.id, name: partner.name, lastSeenAt: Math.max(...ids.map((id) => getDeviceInternal(id).last_seen_at)) } : null,
        current: clone(attachDeviceName(points[0])),
        points: points.slice(0, limit).map(attachDeviceName).map(clone)
      };
    },
    recordStatus(status) {
      const row = {
        id: status.id,
        device_id: status.deviceId,
        device_name: getDeviceInternal(status.deviceId)?.name || null,
        kind: status.kind,
        package_name: status.packageName,
        app_name: status.appName,
        started_at: status.startedAt,
        received_at: status.receivedAt,
        screen_state: status.screenState,
        battery_percent: status.batteryPercent,
        is_charging: status.isCharging
      };
      state.statuses[status.deviceId] = row;
      const device = getDeviceInternal(status.deviceId);
      if (device) device.last_seen_at = status.receivedAt;
      if (!state.events.some((event) => event.id === row.id && event.device_id === row.device_id)) state.events.push(row);
      persist();
    },
    recordPresence(presence) {
      state.presence[presence.deviceId] = {
        device_id: presence.deviceId,
        battery_percent: presence.batteryPercent,
        is_charging: presence.isCharging,
        steps_today: presence.stepsToday ?? null,
        received_at: presence.receivedAt
      };
      const device = getDeviceInternal(presence.deviceId);
      if (device) device.last_seen_at = presence.receivedAt;
      persist();
    },
    recordLocation(location) {
      const row = {
        id: location.id,
        device_id: location.deviceId,
        device_name: getDeviceInternal(location.deviceId)?.name || null,
        latitude: location.latitude,
        longitude: location.longitude,
        accuracy: location.accuracy,
        recorded_at: location.recordedAt,
        received_at: location.receivedAt
      };
      state.locations[location.deviceId] = row;
      const device = getDeviceInternal(location.deviceId);
      if (device) device.last_seen_at = location.receivedAt;
      if (!state.location_events.some((point) => point.id === row.id && point.device_id === row.device_id)) state.location_events.push(row);
      persist();
    },
    unpair(deviceId) {
      const device = getDeviceInternal(deviceId);
      const firstMember = device?.member_id;
      const secondMember = partnerMemberId(device);
      if (!firstMember || !secondMember) return [];
      const affected = [...memberDeviceIds(firstMember), ...memberDeviceIds(secondMember)];
      clearPartnerLinks(firstMember, secondMember);
      persist();
      return affected;
    },
    deleteOldEvents(cutoff) {
      const before = state.events.length;
      state.events = state.events.filter((event) => event.received_at >= cutoff);
      if (state.events.length !== before) persist();
      return before - state.events.length;
    },
    deleteOldLocations(cutoff) {
      const before = state.location_events.length;
      state.location_events = state.location_events.filter((point) => point.recorded_at >= cutoff);
      if (state.location_events.length !== before) persist();
      return before - state.location_events.length;
    },
    close() {
      persist();
    }
  };
}

module.exports = { createDatabase };
