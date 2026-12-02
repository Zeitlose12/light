package com.skymaxx.tiki.light;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.skymaxx.tiki.TikiGambleClient;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import net.minecraft.client.Minecraft;

/**
 * Light: your SkyBlock fishing data from Light's own server (which asks the Hypixel API with Light's key; the key
 * is never in the mod). Read every 10 minutes while you play. Until the key is approved the server answers with an
 * error and Light simply keeps reading menus as before. Prepared for: dye kills, sack value, active pet.
 */
public final class ApiProfile {
    private static final long EVERY_MS = 10L * 60L * 1000L;
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private static volatile JsonObject data;
    private static volatile String status = "not asked yet";
    private static volatile long askedAt;
    private static volatile boolean asking;
    private static int tick;

    private ApiProfile() {
    }

    /** The last answer, or null (no key yet, server down, ...). */
    public static JsonObject data() {
        return data;
    }

    /** Sea creature kills from the API, or -1. Keys: wiki_tiki, titanoboa, jawbus, thunder, ragnarok, ... */
    public static long kills(String mob) {
        JsonObject d = data;
        try {
            if (d == null || !d.has("kills") || !d.getAsJsonObject("kills").has(mob)) return -1;
            return d.getAsJsonObject("kills").get(mob).getAsLong();
        } catch (Throwable t) {
            return -1;
        }
    }

    public static void tick(Minecraft mc) {
        if (mc.player == null || mc.getConnection() == null || asking || ++tick % 100 != 0) return;
        long now = System.currentTimeMillis();
        if (askedAt != 0L && now - askedAt < EVERY_MS) return;
        ask(mc);
    }

    public static void ask(Minecraft mc) {
        if (mc.player == null || asking) return;
        askedAt = System.currentTimeMillis();
        asking = true;
        String uuid = Crew.key(mc.player.getUUID());
        Thread th = new Thread(() -> {
            try {
                HttpRequest req = HttpRequest.newBuilder(URI.create(CrewLive.SERVER + "/profile?uuid=" + uuid)).timeout(Duration.ofSeconds(10))
                    .header("User-Agent", "Light-Mod (Fabric, profile)").GET().build();
                HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
                if (res.statusCode() == 200) {
                    JsonElement root = JsonParser.parseString(res.body());
                    if (root.isJsonObject()) {
                        data = root.getAsJsonObject();
                        status = "ok";
                    }
                } else {
                    status = res.statusCode() + " " + res.body().trim();
                }
            } catch (Throwable t) {
                status = "server not reachable";
                TikiGambleClient.LOGGER.debug("[Light] profile not loaded", t);
            } finally {
                asking = false;
            }
        }, "Light profile");
        th.setDaemon(true);
        th.start();
    }

    /** /light api - what the server sent (for testing). */
    public static int chat() {
        Minecraft mc = Minecraft.getInstance();
        TikiGambleClient.chat("§d[Light] §7Hypixel API: §f" + status);
        JsonObject d = data;
        if (d != null) {
            if (d.has("profile") && !d.get("profile").isJsonNull()) TikiGambleClient.chat("§7  Profile: §f" + d.get("profile").getAsString());
            if (d.has("kills")) {
                StringBuilder b = new StringBuilder();
                for (Map.Entry<String, JsonElement> e : d.getAsJsonObject("kills").entrySet()) {
                    if (b.length() > 0) b.append("§8, ");
                    b.append("§7").append(e.getKey()).append(" §f").append(String.format(java.util.Locale.ROOT, "%,d", e.getValue().getAsLong()));
                }
                TikiGambleClient.chat("§7  Kills: " + (b.length() == 0 ? "§8none" : b));
            }
            TikiGambleClient.chat("§7  Sacks: " + (d.has("sacks") && !d.get("sacks").isJsonNull() ? "§a" + d.getAsJsonObject("sacks").size() + " items" : "§8hidden (turn on the inventory API in SkyBlock settings)"));
            if (d.has("pet") && !d.get("pet").isJsonNull()) TikiGambleClient.chat("§7  Pet: §f" + d.getAsJsonObject("pet").get("type").getAsString());
        }
        ask(mc);
        TikiGambleClient.chat("§8  Asking again now - try /light api in a few seconds.");
        return 1;
    }
}
