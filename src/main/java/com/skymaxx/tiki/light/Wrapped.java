package com.skymaxx.tiki.light;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.skymaxx.tiki.TikiGambleClient;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

/**
 * Light Wrapped: your fishing month and year. Light keeps one small bucket per month in
 * config/light/wrapped.json (sea creatures caught, kills of the gambling mobs, rare drops, time with a rod).
 * Everything stays on your PC - nothing of this is ever sent anywhere.
 */
public final class Wrapped {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    /** One month (or a whole year, summed up). */
    public static final class Month {
        public Map<String, Long> catches = new HashMap<>();
        public Map<String, Long> kills = new HashMap<>();
        public long rodMs;
        public int drops;
        public long value;
        public int rng;
        public long longestDry;
        public String longestDryMob;
        public Best best;

        public long caught() {
            long n = 0;
            for (long v : catches.values()) n += v;
            return n;
        }

        public long killed() {
            long n = 0;
            for (long v : kills.values()) n += v;
            return n;
        }

        public boolean empty() {
            return caught() == 0 && killed() == 0 && rodMs < 60_000L;
        }

        void add(Month o) {
            o.catches.forEach((k, v) -> catches.merge(k, v, Long::sum));
            o.kills.forEach((k, v) -> kills.merge(k, v, Long::sum));
            rodMs += o.rodMs;
            drops += o.drops;
            value += o.value;
            rng += o.rng;
            if (o.longestDry > longestDry) {
                longestDry = o.longestDry;
                longestDryMob = o.longestDryMob;
            }
            if (o.best != null && (best == null || o.best.price > best.price)) best = o.best;
        }
    }

    public static final class Best {
        public String drop;
        public String mob;
        public String mobName;
        public long price;
        public long ms;
        public long dry;
    }

    private static final class Data {
        Map<String, Month> months = new HashMap<>();
        boolean imported;
    }

    private static Data data;
    private static boolean dirty;
    private static long savedAt;
    private static int tick;
    /** The import just ran (it already counted the entry being recorded). */
    private static boolean importedNow;

    private Wrapped() {
    }

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve(LightFiles.FOLDER).resolve("wrapped.json");
    }

    private static Data data() {
        if (data != null) return data;
        Data d = null;
        try {
            Path f = file();
            if (Files.exists(f)) d = GSON.fromJson(Files.readString(f, StandardCharsets.UTF_8), Data.class);
        } catch (Throwable t) {
            TikiGambleClient.LOGGER.warn("[Light] could not read wrapped.json", t);
        }
        if (d == null) d = new Data();
        if (d.months == null) d.months = new HashMap<>();
        data = d;
        if (!d.imported) {
            // first start with Wrapped: fill the months from the History Light already has
            d.imported = true;
            importedNow = true;
            try {
                for (GambleLog.Entry e : GambleLog.entries()) {
                    if (e.test) continue;
                    count(month(e.ms), e);
                }
            } catch (Throwable t) {
                TikiGambleClient.LOGGER.debug("[Light] wrapped import", t);
            }
            dirty = true;
            save();
        }
        return d;
    }

    static String key(long ms) {
        return YearMonth.from(Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())).toString();
    }

    private static Month month(long ms) {
        return data().months.computeIfAbsent(key(ms), k -> new Month());
    }

    private static void count(Month m, GambleLog.Entry e) {
        m.kills.merge(e.mob, 1L, Long::sum);
        if (e.drop == null) {
            if (e.dry > m.longestDry) {
                m.longestDry = e.dry;
                m.longestDryMob = e.mobName;
            }
            return;
        }
        if (!GambleLog.worthy(e)) return;
        m.drops++;
        if (e.fanfare) m.rng++;
        if (e.price > 0) {
            m.value += e.price;
            best(m, e);
        } else if (m.best == null) {
            best(m, e);
        }
    }

    private static void best(Month m, GambleLog.Entry e) {
        if (m.best != null && m.best.price >= e.price) return;
        Best b = new Best();
        b.drop = e.drop;
        b.mob = e.mob;
        b.mobName = e.mobName;
        b.price = e.price;
        b.ms = e.ms;
        b.dry = e.dry;
        m.best = b;
    }

    /** A gambling mob was killed (from GambleLog, real kills only). */
    public static void onRecord(GambleLog.Entry e) {
        if (e == null || e.test) return;
        boolean first = data == null;
        data();
        if (first && importedNow) {
            importedNow = false;
            return;
        }
        count(month(e.ms), e);
        dirty = true;
    }

    /** The price of a drop came in after the kill. */
    public static void onPrice(GambleLog.Entry e, long old) {
        if (e == null || e.test || e.price <= 0 || !GambleLog.worthy(e)) return;
        Month m = month(e.ms);
        m.value += e.price - Math.max(0L, old);
        best(m, e);
        dirty = true;
    }

    /** A drop got the RNG fanfare after it was recorded. */
    public static void onFanfare(GambleLog.Entry e) {
        month(e.ms).rng++;
        dirty = true;
    }

    /** A sea creature was caught (from its catch message; a double hook counts 2). */
    public static void onCatch(String creature, int n) {
        if (creature == null || n <= 0) return;
        month(System.currentTimeMillis()).catches.merge(creature, (long) n, Long::sum);
        dirty = true;
    }

    /** Once per tick: time with a rod, and saving now and then. */
    public static void tick(Minecraft mc) {
        if (mc == null || mc.player == null) return;
        if (++tick % 20 == 0 && FishStats.fishedRecently(mc, 30_000L)) {
            month(System.currentTimeMillis()).rodMs += 1000L;
            dirty = true;
        }
        if (dirty && System.currentTimeMillis() - savedAt > 60_000L) save();
    }

    public static void save() {
        if (data == null || !dirty) return;
        dirty = false;
        savedAt = System.currentTimeMillis();
        try {
            Path f = file();
            Files.createDirectories(f.getParent());
            Files.writeString(f, GSON.toJson(data), StandardCharsets.UTF_8);
        } catch (Throwable t) {
            TikiGambleClient.LOGGER.warn("[Light] could not save wrapped.json", t);
        }
    }

    /** One month ("2026-12"), or a whole year ("2026"). Never null. */
    public static Month get(String period) {
        Month out = new Month();
        for (Map.Entry<String, Month> e : data().months.entrySet()) {
            if (e.getKey().equals(period) || e.getKey().startsWith(period + "-")) out.add(e.getValue());
        }
        return out;
    }

    public static String thisMonth() {
        return key(System.currentTimeMillis());
    }

    public static String lastMonth() {
        return YearMonth.now().minusMonths(1).toString();
    }

    public static String thisYear() {
        return String.valueOf(YearMonth.now().getYear());
    }
}
