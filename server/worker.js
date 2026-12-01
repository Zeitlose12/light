// Light Crew live looks - Cloudflare Worker (free plan).
//
// GET  /looks  -> {"<uuid>": {"line": 4, "bobber": 5, "t": 1764600000000}, ...}
// POST /look   -> body {"name", "uuid", "serverId", "line", "bobber"}
//
// Who may set a look: only members of crew.json on GitHub (Grundsteuer decides who is in the crew), and only
// their own look. The client proves who it is the same way a Minecraft server checks a login: it calls Mojang's
// "join" with a random serverId, and this worker asks Mojang "hasJoined?" for that name + serverId. The
// player's Minecraft token never leaves the player's PC.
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
  const res = json(looks, 200, 20);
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
  let body;
  try {
    body = await request.json();
  } catch {
    return text("Bad request", 400);
  }
  const name = String(body.name || "");
  const uuid = String(body.uuid || "").replace(/-/g, "").toLowerCase();
  const serverId = String(body.serverId || "");
  const line = Number(body.line);
  const bobber = Number(body.bobber);
  if (!/^\w{3,16}$/.test(name) || !/^[0-9a-f]{32}$/.test(uuid) || !/^[0-9a-f]{16,40}$/.test(serverId)) return text("Bad request", 400);
  if (!Number.isInteger(line) || !Number.isInteger(bobber) || line < 0 || bobber < 0 || line > MAX_STYLE || bobber > MAX_STYLE) return text("Bad look", 400);

  // 1) in the crew?
  const members = await crewMembers(env, ctx);
  if (!members.has(uuid)) return text("Not in the Light Crew", 403);

  // 2) really this player? (Mojang session check)
  const check = await fetch("https://sessionserver.mojang.com/session/minecraft/hasJoined?username=" + encodeURIComponent(name) + "&serverId=" + encodeURIComponent(serverId));
  if (check.status !== 200) return text("Login check failed", 401);
  const profile = await check.json();
  if (String(profile.id || "").toLowerCase() !== uuid) return text("Login check failed", 401);

  // 3) save (one key for all looks; only a few writes a day)
  const looks = (await env.CREW.get(LOOKS_KEY, "json")) || {};
  looks[uuid] = { line, bobber, t: Date.now() };
  await env.CREW.put(LOOKS_KEY, JSON.stringify(looks));
  ctx.waitUntil(caches.default.delete(new Request(new URL("/looks", request.url).toString(), { method: "GET" })));
  return json({ ok: true });
}
