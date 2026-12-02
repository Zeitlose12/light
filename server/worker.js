// Light Crew live looks - Cloudflare Worker (free plan).
//
// GET  /looks  -> {"<uuid>": {"line": 4, "bobber": 5, "t": 1764600000000}, ...}
// POST /look   -> {"payload": "{name, uuid, ts, line, bobber, c}", "sig", "key", "keyExpires", "keySig"}
//      Any Light user may set their own cosmetics ("c"); line and bobber only for Light Crew members.
// GET  /profile?uuid=<32 hex> -> only what Light needs from the player's selected SkyBlock profile
//      (sea creature kills, fishing xp, sacks, active pet). Uses the secret HYPIXEL_KEY, never sent anywhere else.
//      This is not a general Hypixel API proxy: fixed fields only, cached 5 min per player, rate limited.
//
// Who may set a look: every player sets only their own look (checked with Mojang below). Line and bobber
// only count for members of crew.json on GitHub (Grundsteuer decides who is in the crew). The client proves who it is the same way a Minecraft server checks a login: it calls Mojang's
// "join" with a random serverId, and this worker asks Mojang "hasJoined?" for that name + serverId. The
// player's Minecraft token never leaves the player's PC.
// (Now: the Minecraft profile key - Mojang signed the player's public key, the player signs the look with
// the private key, which never leaves the PC. No call to Mojang's session server is needed.)
//
// Bindings (Worker -> Settings): KV namespace "CREW", text variable CREW_JSON_URL.

const LOOKS_KEY = "looks";
const MAX_STYLE = 63;

export default {
  async fetch(request, env, ctx) {
    const url = new URL(request.url);
    try {
      if (request.method === "GET" && url.pathname === "/looks") return await getLooks(request, env, ctx);
      if (request.method === "POST" && url.pathname === "/look") return await setLook(request, env, ctx);
      if (request.method === "GET" && url.pathname === "/profile") return await getProfile(url, request, env);
      if (request.method === "GET" && url.pathname === "/") return text("Light Crew server is running.");
      return text("Not found", 404);
    } catch (e) {
      return text("Server error", 500);
    }
  },
};

function text(body, status = 200) {
  return new Response(body, { status, headers: { "content-type": "text/plain; charset=utf-8" } });
}

function json(obj, status = 200, maxAge = 0) {
  const headers = { "content-type": "application/json" };
  if (maxAge > 0) headers["cache-control"] = "public, max-age=" + maxAge;
  return new Response(JSON.stringify(obj), { status, headers });
}

// Cached for 20 s at Cloudflare, so many players reading costs very few KV reads.
async function getLooks(request, env, ctx) {
  const cache = caches.default;
  const key = new Request(new URL("/looks", request.url).toString(), { method: "GET" });
  const hit = await cache.match(key);
  if (hit) return hit;
  const looks = (await env.CREW.get(LOOKS_KEY, "json")) || {};
  const pub = {};
  for (const [k, v] of Object.entries(looks)) {
    const { th, ts, ...rest } = v; // never publish the token hash
    pub[k] = rest;
  }
  const res = json(pub, 200, 20);
  ctx.waitUntil(cache.put(key, res.clone()));
  return res;
}

async function crewMembers(env, ctx) {
  const cache = caches.default;
  const key = new Request("https://light-crew.internal/members");
  let res = await cache.match(key);
  if (!res) {
    const gh = await fetch(env.CREW_JSON_URL, { cf: { cacheTtl: 60 } });
    if (!gh.ok) throw new Error("crew.json " + gh.status);
    const body = await gh.text();
    res = new Response(body, { headers: { "cache-control": "public, max-age=60" } });
    ctx.waitUntil(cache.put(key, res.clone()));
  }
  const data = JSON.parse(await res.text());
  const set = new Set();
  for (const m of data.members || []) if (m.uuid) set.add(String(m.uuid).replace(/-/g, "").toLowerCase());
  return set;
}

async function setLook(request, env, ctx) {
  let outer;
  try {
    outer = await request.json();
  } catch {
    return text("Bad request", 400);
  }
  let body;
  try {
    body = JSON.parse(String(outer.payload || ""));
  } catch {
    return text("Bad request", 400);
  }
  const name = String(body.name || "");
  const uuid = String(body.uuid || "").replace(/-/g, "").toLowerCase();
  const ts = Number(body.ts);
  const line = Number(body.line);
  const bobber = Number(body.bobber);
  if (!/^\w{3,16}$/.test(name) || !/^[0-9a-f]{32}$/.test(uuid) || !Number.isFinite(ts)) return text("Bad request", 400);
  if (!Number.isInteger(line) || !Number.isInteger(bobber) || line < 0 || bobber < 0 || line > MAX_STYLE || bobber > MAX_STYLE) return text("Bad look", 400);
  if (Math.abs(Date.now() - ts) > 5 * 60 * 1000) return text("Clock off", 400);

  // 0) really this player?
  //    a) Minecraft profile key: Mojang signed the key, the player signed the look with it (strong), or
  //    b) the player's private Light token: the first look shared binds the UUID to it (for players whose
  //       chat keys are turned off by a mod).
  let strong = false;
  if (outer.key && outer.sig) {
    const proof = await verifyProfileKey(env, uuid, outer);
    strong = proof === true && (await verifyRsa("SHA-256", b64(outer.key), b64(outer.sig), new TextEncoder().encode(String(outer.payload))));
  }
  const token = String(outer.token || "");
  const th = /^[0-9a-f]{64}$/.test(token) ? await sha256hex(token) : null;

  // 1) in the crew? (only matters for line and bobber)
  const members = await crewMembers(env, ctx);
  const crew = members.has(uuid);
  const cos = cleanCosmetics(body.c);
  if (!crew && !cos && body.delete !== true) return text("Nothing to save", 400);

  // 3) save (one key for all looks; only a few writes a day)
  const looks = (await env.CREW.get(LOOKS_KEY, "json")) || {};
  const now = Date.now();
  const old = looks[uuid];
  if (!strong) {
    if (!th) return text("Login check failed", 401);
    // bound to another PC: only after 14 days without changes may a new install take it over
    if (old && old.th && old.th !== th && now - (old.t || 0) < 14 * 86400000) return text("This UUID is bound to another Light install (free again 14 days after its last change)", 401);
  }
  if (body.delete === true) {
    // "Delete my look": forget this player completely
    if (looks[uuid]) {
      delete looks[uuid];
      await env.CREW.put(LOOKS_KEY, JSON.stringify(looks));
    }
    return json({ ok: true, deleted: true });
  }
  if (old && now - (old.t || 0) < 10000) return text("Too fast, try again in a few seconds", 429); // saves KV writes
  if (old && old.ts && ts <= old.ts) return text("Old request", 409); // a copied request can't be sent again
  const entry = { t: now, ts };
  if (th) entry.th = th;
  else if (old && old.th) entry.th = old.th;
  if (crew) {
    entry.line = line;
    entry.bobber = bobber;
  }
  if (cos && (cos.w >= 0 || cos.a >= 0 || cos.g)) entry.c = cos;
  if (entry.line === undefined && !entry.c) delete looks[uuid];
  else looks[uuid] = entry;
  // forget players who haven't changed anything for 90 days (keeps the list small)
  for (const [k, v] of Object.entries(looks)) if (now - (v.t || 0) > 90 * 86400000) delete looks[k];
  await env.CREW.put(LOOKS_KEY, JSON.stringify(looks));
  ctx.waitUntil(caches.default.delete(new Request(new URL("/looks", request.url).toString(), { method: "GET" })));
  return json({ ok: true });
}

// ---------------------------------------------------------------- Hypixel profile (fishing data for Light)

const PROFILE_TTL = 5 * 60 * 1000;
const PROFILE_CACHE = new Map(); // per Worker instance
const RATE = new Map(); // ip -> [windowStart, count]
const SEA = ["wiki_tiki", "titanoboa", "lord_jawbus", "jawbus", "thunder", "ragnarok", "plhlegblast", "yeti", "reindrake", "grim_reaper"];

function limited(ip) {
  const now = Date.now();
  const r = RATE.get(ip);
  if (!r || now - r[0] > 60000) {
    RATE.set(ip, [now, 1]);
    return false;
  }
  r[1]++;
  return r[1] > 12; // 12 profile lookups per minute per player is plenty for Light
}

async function getProfile(url, request, env) {
  const uuid = String(url.searchParams.get("uuid") || "").replace(/-/g, "").toLowerCase();
  if (!/^[0-9a-f]{32}$/.test(uuid)) return text("Bad request", 400);
  if (!env.HYPIXEL_KEY) return text("No API key yet", 503);
  const hit = PROFILE_CACHE.get(uuid);
  if (hit && Date.now() - hit.t < PROFILE_TTL) return json(hit.data);
  if (limited(request.headers.get("cf-connecting-ip") || "?")) return text("Slow down", 429);

  const res = await fetch("https://api.hypixel.net/v2/skyblock/profiles?uuid=" + uuid, { headers: { "API-Key": env.HYPIXEL_KEY } });
  if (res.status !== 200) return text("Hypixel " + res.status, res.status === 429 ? 429 : 502);
  const body = await res.json();
  const profiles = (body && body.profiles) || [];
  const p = profiles.find((x) => x.selected) || profiles[0];
  if (!p || !p.members || !p.members[uuid]) return json({ profile: null });
  const m = p.members[uuid];

  const kills = {};
  const raw = (m.bestiary && m.bestiary.kills) || {};
  for (const [k, v] of Object.entries(raw)) {
    for (const mob of SEA) {
      if (k === mob || k.startsWith(mob + "_")) {
        const key = mob === "lord_jawbus" ? "jawbus" : mob;
        kills[key] = (kills[key] || 0) + (Number(v) || 0);
      }
    }
  }
  const pets = (m.pets_data && m.pets_data.pets) || [];
  const active = pets.find((x) => x.active);
  const data = {
    profile: p.cute_name || null,
    kills,
    fishingXp: (m.player_data && m.player_data.experience && m.player_data.experience.SKILL_FISHING) || null,
    sacks: (m.inventory && m.inventory.sacks_counts) || null, // null = the player's inventory API is off
    pet: active ? { type: active.type, tier: active.tier, exp: active.exp } : null,
    t: Date.now(),
  };
  PROFILE_CACHE.set(uuid, { t: Date.now(), data });
  if (PROFILE_CACHE.size > 2000) PROFILE_CACHE.clear();
  return json(data);
}

function num(v, lo, hi, def) {
  const n = Number(v);
  return Number.isFinite(n) ? Math.max(lo, Math.min(hi, n)) : def;
}

// Only known fields, clamped - nothing else is stored.
function cleanCosmetics(c) {
  if (!c || typeof c !== "object") return null;
  return {
    w: Math.round(num(c.w, -1, 15, -1)),
    ws: num(c.ws, 0.2, 3, 1),
    wz: num(c.wz, 0.6, 1.4, 1),
    a: Math.round(num(c.a, -1, 15, -1)),
    aa: Math.round(num(c.aa, 4, 40, 14)),
    as: num(c.as, 0.2, 5, 1.6),
    g: c.g === true,
  };
}

// ---------------------------------------------------------------- Minecraft profile key check

function b64(s) {
  const bin = atob(String(s || ""));
  const out = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
  return out;
}

async function verifyRsa(hash, spki, signature, data) {
  try {
    const key = await crypto.subtle.importKey("spki", spki, { name: "RSASSA-PKCS1-v1_5", hash }, false, ["verify"]);
    return await crypto.subtle.verify("RSASSA-PKCS1-v1_5", key, signature, data);
  } catch {
    return false;
  }
}

let MOJANG_KEYS = null; // per Worker instance

// Mojang's public keys for player certificates: from the MOJANG_KEYS variable (JSON of
// api.minecraftservices.com/publickeys) or fetched from Mojang.
async function mojangKeys(env) {
  if (MOJANG_KEYS) return MOJANG_KEYS;
  let data = null;
  if (env.MOJANG_KEYS) {
    try {
      data = JSON.parse(env.MOJANG_KEYS);
    } catch {}
  }
  if (!data) {
    const res = await fetch("https://api.minecraftservices.com/publickeys");
    if (res.ok) data = await res.json();
  }
  if (!data || !data.playerCertificateKeys) return null;
  MOJANG_KEYS = data.playerCertificateKeys.map((k) => b64(k.publicKey));
  return MOJANG_KEYS;
}

// Same check Minecraft servers do for chat keys: Mojang signed (uuid, expiry, public key) with SHA1withRSA.
async function verifyProfileKey(env, uuid, outer) {
  const expires = Number(outer.keyExpires);
  if (!Number.isFinite(expires) || expires < Date.now()) return "key expired";
  const keys = await mojangKeys(env);
  if (!keys) return "Mojang keys not available";
  const pub = b64(outer.key);
  const signed = new Uint8Array(24 + pub.length);
  const dv = new DataView(signed.buffer);
  dv.setBigUint64(0, BigInt("0x" + uuid.slice(0, 16)));
  dv.setBigUint64(8, BigInt("0x" + uuid.slice(16)));
  dv.setBigUint64(16, BigInt(expires));
  signed.set(pub, 24);
  const keySig = b64(outer.keySig);
  for (const k of keys) if (await verifyRsa("SHA-1", k, keySig, signed)) return true;
  return "key not signed by Mojang";
}

async function sha256hex(s) {
  const d = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(s));
  return [...new Uint8Array(d)].map((b) => b.toString(16).padStart(2, "0")).join("");
}
