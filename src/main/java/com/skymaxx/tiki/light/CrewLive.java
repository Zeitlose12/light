package com.skymaxx.tiki.light;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.skymaxx.tiki.TikiGambleClient;
import com.skymaxx.tiki.config.TikiConfig;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.world.entity.player.Player;

/**
 * Light Crew: looks go live through Light's own small server (a free Cloudflare Worker).
 * <ul>
 *   <li>Everyone with Light reads the crew's looks: every 5 minutes, every 30 seconds while a crew member is in
 *       your lobby.</li>
 *   <li>A crew member who picks a line / bobber in the Cosmetics tab sends it there. To prove who they are, Light
 *       does what joining a Minecraft server does: it tells Mojang "I join server X" and the Light server asks
 *       Mojang "did this player join X?". The Minecraft login token stays on the PC and is never sent to Light.</li>
 *   <li>Who is in the crew is still only crew.json on GitHub (Grundsteuer). If the server can't be reached, the
 *       looks from crew.json are used.</li>
 * </ul>
 */
public final class CrewLive {
    public static final String SERVER = "https://light-crew.grundsteuer.workers.dev";
    private static final long SLOW_MS = 5L * 60L * 1000L;
    private static final long FAST_MS = 30L * 1000L;
    /** uuid (no dashes) -> {line, bobber} */
    private static final Map<String, int[]> LIVE = new ConcurrentHashMap<>();
    /** uuid -> cosmetics (wings, aura, glint) of every Light user who set some */
    private static final Map<String, com.skymaxx.tiki.light.cosmetic.Look> COS = new ConcurrentHashMap<>();
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private static volatile long fetchedAt;
    private static volatile boolean fetching;
    private static volatile boolean loadedOnce;
    private static volatile long pushAt = -1L;
    private static volatile boolean pushing;
    /** When the last look was sent: the server takes one change per 10 s, so the next one waits for that. */
    private static volatile long sentAt;
    private static volatile boolean announce;
    private static volatile boolean warned;
    /** "Delete my look": the next push asks the server to forget you. */
    private static volatile boolean deleting;
    private static int tick;

    private CrewLive() {
    }

    private static TikiConfig cfg() {
        return TikiGambleClient.config;
    }

    /** The live look of a crew member, or null (then crew.json's look counts). */
    public static int[] look(String uuid) {
        return LIVE.get(uuid);
    }

    /** Deletes your look on Light's server (your cosmetics are switched off here too). */
    public static void deleteMine() {
        TikiConfig c = cfg();
        if (c != null) {
            c.cosWings = -1;
            c.cosAura = -1;
            c.cosGlint = false;
            c.save();
        }
        deleting = true;
        announce = true;
        pushAt = System.currentTimeMillis();
    }

    /** Another Light user's cosmetics, or null. */
    public static com.skymaxx.tiki.light.cosmetic.Look cosmetic(String uuid) {
        return COS.get(uuid);
    }

    /** Called when you change your look (line, bobber, wings, aura, glint): sent 3 s after your last change. */
    public static void changed() {
        pushAt = System.currentTimeMillis() + 3_000L;
        announce = true;
    }

    public static void tick() {
        TikiConfig c = cfg();
        if (c == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        long now = System.currentTimeMillis();
        if (pushAt > 0 && now >= pushAt && now - sentAt < 11_000L) pushAt = sentAt + 11_000L;
        if (pushAt > 0 && now >= pushAt && !pushing) {
            pushAt = -1L;
            sentAt = now;
            push(mc);
        }
        // reading others' looks: crew looks and/or cosmetics switched on (your own look is always shared)
        if (!c.crewCosmetics && !c.cosShowOthers && loadedOnce) return;
        if (++tick % 20 != 0 || fetching) return;
        boolean crewHere = false;
        for (Player p : mc.level.players()) {
            String k = Crew.key(p.getUUID());
            if (p != mc.player && (Crew.byUuid(k) != null || COS.containsKey(k))) {
                crewHere = true;
                break;
            }
        }
        if (fetchedAt != 0L && now - fetchedAt < (crewHere ? FAST_MS : SLOW_MS)) return;
        fetchedAt = now;
        fetching = true;
        Thread th = new Thread(CrewLive::fetch, "Light crew live");
        th.setDaemon(true);
        th.start();
    }

    private static void fetch() {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(SERVER + "/looks")).timeout(Duration.ofSeconds(8))
                .header("User-Agent", "Light-Mod (Fabric, crew looks)").GET().build();
            HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() != 200) return;
            JsonElement root = JsonParser.parseString(res.body());
            if (!root.isJsonObject()) return;
            Map<String, int[]> fresh = new java.util.HashMap<>();
            Map<String, com.skymaxx.tiki.light.cosmetic.Look> cos = new java.util.HashMap<>();
            for (Map.Entry<String, JsonElement> e : root.getAsJsonObject().entrySet()) {
                if (!e.getKey().matches("[0-9a-f]{32}") || !e.getValue().isJsonObject()) continue;
                JsonObject o = e.getValue().getAsJsonObject();
                if (o.has("c") && o.get("c").isJsonObject()) {
                    com.skymaxx.tiki.light.cosmetic.Look l = com.skymaxx.tiki.light.cosmetic.Look.fromJson(o.getAsJsonObject("c"));
                    if (l.any()) cos.put(e.getKey(), l);
                }
                if (!o.has("line") || !o.has("bobber")) continue;
                fresh.put(e.getKey(), new int[]{o.get("line").getAsInt(), o.get("bobber").getAsInt()});
            }
            LIVE.clear();
            LIVE.putAll(fresh);
            COS.clear();
            COS.putAll(cos);
            if (!loadedOnce) {
                loadedOnce = true;
                // your current pick isn't on the server yet (e.g. picked before this update): share it once, quietly
                Minecraft mc = Minecraft.getInstance();
                TikiConfig c = cfg();
                if (c != null && mc.player != null) {
                    String me = Crew.key(mc.player.getUUID());
                    int[] mine = LIVE.get(me);
                    com.skymaxx.tiki.light.cosmetic.Look local = com.skymaxx.tiki.light.cosmetic.Look.local();
                    com.skymaxx.tiki.light.cosmetic.Look server = COS.get(me);
                    boolean crewOff = Crew.isLocalCrew() && (mine == null || mine[0] != c.crewLine || mine[1] != c.crewBobber);
                    boolean cosOff = local.any() ? !local.same(server) : server != null;
                    if (crewOff || cosOff) pushAt = System.currentTimeMillis();
                }
            }
        } catch (Throwable t) {
            TikiGambleClient.LOGGER.debug("[Light] crew looks not loaded", t);
        } finally {
            fetching = false;
        }
    }

    private static void push(Minecraft mc) {
        TikiConfig c = cfg();
        if (c == null) return;
        com.skymaxx.tiki.light.cosmetic.Look look = com.skymaxx.tiki.light.cosmetic.Look.local();
        String meKey = Crew.key(mc.getUser().getProfileId());
        boolean del = deleting;
        deleting = false;
        if (!del && !Crew.isLocalCrew() && !look.any() && !COS.containsKey(meKey)) return; // nothing to share
        User user = mc.getUser();
        int line = c.crewLine;
        int bobber = c.crewBobber;
        boolean say = announce;
        announce = false;
        pushing = true;
        Thread th = new Thread(() -> {
            try {
                // signed with your Minecraft profile key (the one Minecraft uses for chat): the private key stays on
                // this PC; the server checks Mojang's signature on the public key and yours on the look
                // Without a profile key (e.g. chat keys turned off by a mod) Light uses a private token kept in
                // config/light/look_token.txt: the first look you share binds your UUID to it.
                java.util.Optional<net.minecraft.world.entity.player.ProfileKeyPair> kp = java.util.Optional.empty();
                try {
                    kp = mc.getProfileKeyPairManager().prepareKeyPair().get(15, java.util.concurrent.TimeUnit.SECONDS);
                } catch (Throwable ignored) {
                }
                JsonObject body = new JsonObject();
                body.addProperty("name", user.getName());
                body.addProperty("uuid", Crew.key(user.getProfileId()));
                body.addProperty("ts", System.currentTimeMillis());
                body.addProperty("line", line);
                body.addProperty("bobber", bobber);
                body.add("c", look.toJson());
                if (del) body.addProperty("delete", true);
                String payload = body.toString();
                java.util.Base64.Encoder b64 = java.util.Base64.getEncoder();
                JsonObject env = new JsonObject();
                env.addProperty("payload", payload);
                env.addProperty("token", token());
                if (kp.isPresent()) {
                    net.minecraft.world.entity.player.ProfilePublicKey.Data d = kp.get().publicKey().data();
                    java.security.Signature sig = java.security.Signature.getInstance("SHA256withRSA");
                    sig.initSign(kp.get().privateKey());
                    sig.update(payload.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    env.addProperty("sig", b64.encodeToString(sig.sign()));
                    env.addProperty("key", b64.encodeToString(d.key().getEncoded()));
                    env.addProperty("keyExpires", d.expiresAt().toEpochMilli());
                    env.addProperty("keySig", b64.encodeToString(d.keySignature()));
                }
                HttpRequest req = HttpRequest.newBuilder(URI.create(SERVER + "/look")).timeout(Duration.ofSeconds(10))
                    .header("User-Agent", "Light-Mod (Fabric, crew looks)").header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(env.toString())).build();
                HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
                if (res.statusCode() == 200) {
                    String me = Crew.key(user.getProfileId());
                    if (Crew.isLocalCrew()) LIVE.put(me, new int[]{line, bobber});
                    if (look.any()) COS.put(me, look);
                    else COS.remove(me);
                    if (del) {
                        LIVE.remove(me);
                        COS.remove(me);
                        TikiGambleClient.chat("§d[Light] §7Your look was deleted from Light's server.");
                    } else if (say) TikiGambleClient.chat("§d[Light] §7Your look is live for other Light users.");
                } else if (res.statusCode() == 429) {
                    // too fast: quietly try again once the server takes the next change (your newest pick is sent)
                    if (pushAt < 0) pushAt = System.currentTimeMillis() + 11_000L;
                    if (say) announce = true;
                    if (del) deleting = true;
                } else if (say || !warned) {
                    warned = true;
                    TikiGambleClient.chat("§c[Light] Your look couldn't be shared (" + res.statusCode() + " " + res.body().trim() + "). It shows for you anyway.");
                }
            } catch (Throwable t) {
                TikiGambleClient.LOGGER.debug("[Light] crew look not sent", t);
                if (say || !warned) {
                    warned = true;
                    TikiGambleClient.chat("§c[Light] Your look couldn't be shared right now (" + t.getClass().getSimpleName() + "). It shows for you anyway.");
                }
            } finally {
                pushing = false;
            }
        }, "Light crew look");
        th.setDaemon(true);
        th.start();
    }

    /**
     * Where the look token lives: once per PC in your user folder, so every launcher (Modrinth, NoRisk, Prism,
     * CurseForge, the normal launcher), every instance and every Minecraft version finds the same one.
     * Windows: %APPDATA%\\.light, Mac: ~/Library/Application Support/Light, Linux: ~/.light
     */
    private static java.nio.file.Path tokenFile() {
        String os = System.getProperty("os.name", "").toLowerCase(java.util.Locale.ROOT);
        String home = System.getProperty("user.home", ".");
        String appdata = System.getenv("APPDATA");
        if (os.contains("win") && appdata != null && !appdata.isBlank()) return java.nio.file.Path.of(appdata, ".light", "look_token.txt");
        if (os.contains("mac")) return java.nio.file.Path.of(home, "Library", "Application Support", "Light", "look_token.txt");
        return java.nio.file.Path.of(home, ".light", "look_token.txt");
    }

    /** Your private look token, made once per PC. Only ever sent to Light's server. */
    private static String token() {
        try {
            java.nio.file.Path f = tokenFile();
            if (java.nio.file.Files.isRegularFile(f)) {
                String t = java.nio.file.Files.readString(f).trim();
                if (t.matches("[0-9a-f]{64}")) return t;
            }
            String t = null;
            // a token from an older Light (in this instance's config) moves to the central place
            java.nio.file.Path old = net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve(LightFiles.FOLDER).resolve("look_token.txt");
            if (java.nio.file.Files.isRegularFile(old)) {
                String o = java.nio.file.Files.readString(old).trim();
                if (o.matches("[0-9a-f]{64}")) t = o;
            }
            if (t == null) {
                byte[] r = new byte[32];
                new java.security.SecureRandom().nextBytes(r);
                StringBuilder b = new StringBuilder();
                for (byte x : r) b.append(String.format("%02x", x));
                t = b.toString();
            }
            java.nio.file.Files.createDirectories(f.getParent());
            java.nio.file.Files.writeString(f, t);
            return t;
        } catch (Throwable t) {
            return "";
        }
    }

    private static int clamp(int v, int n) {
        return v < 0 || v >= n ? 0 : v;
    }
}
