package com.skymaxx.tiki.light.cosmetic;

import com.google.gson.JsonObject;
import com.skymaxx.tiki.TikiGambleClient;
import com.skymaxx.tiki.config.TikiConfig;

/** Light: one player's cosmetics (aura, glint). -1 = off. */
public final class Look {
    public static final String[] AURAS = {"Cherry", "Snow", "Ash", "Soul", "Spore"};

    public int aura = -1;
    public int auraAmount = 14;
    public float auraSpeed = 1.6f;
    public boolean glint;

    public boolean any() {
        return this.aura >= 0 || this.glint;
    }

    private static float clamp(float v, float lo, float hi) {
        return Float.isNaN(v) ? lo : Math.max(lo, Math.min(hi, v));
    }

    /** Your own look from the config. */
    public static Look local() {
        TikiConfig c = TikiGambleClient.config;
        Look l = new Look();
        if (c == null) return l;
        l.aura = c.cosAura < AURAS.length ? c.cosAura : -1;
        l.auraAmount = Math.max(4, Math.min(40, c.cosAuraAmount));
        l.auraSpeed = clamp(c.cosAuraSpeed, 0.2f, 5f);
        l.glint = c.cosGlint;
        return l;
    }

    public JsonObject toJson() {
        JsonObject o = new JsonObject();
        o.addProperty("a", this.aura);
        o.addProperty("aa", this.auraAmount);
        o.addProperty("as", this.auraSpeed);
        o.addProperty("g", this.glint);
        return o;
    }

    public static Look fromJson(JsonObject o) {
        Look l = new Look();
        try {
            if (o.has("a")) l.aura = Math.max(-1, Math.min(AURAS.length - 1, o.get("a").getAsInt()));
            if (o.has("aa")) l.auraAmount = Math.max(4, Math.min(40, o.get("aa").getAsInt()));
            if (o.has("as")) l.auraSpeed = clamp(o.get("as").getAsFloat(), 0.2f, 5f);
            if (o.has("g")) l.glint = o.get("g").getAsBoolean();
        } catch (Throwable ignored) {
        }
        return l;
    }

    public boolean same(Look o) {
        return o != null && o.aura == this.aura && o.glint == this.glint
            && o.auraAmount == this.auraAmount && Math.abs(o.auraSpeed - this.auraSpeed) < 0.01f;
    }
}
