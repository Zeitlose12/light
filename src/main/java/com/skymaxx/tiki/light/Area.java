package com.skymaxx.tiki.light;

import com.skymaxx.tiki.detect.DropLines;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;

/**
 * Light: the SkyBlock area from the tab list ("Area: Backwater Bayou"). Fishing animations only start where their
 * sea creatures live, so a Diana, dungeon or slayer fight can never start one. If the tab list shows no area
 * (tab widgets turned off, not on SkyBlock), nothing is blocked.
 */
public final class Area {
    private static String area = "";
    private static long readMs;

    private Area() {
    }

    /** Lower-case area name, "" if unknown. */
    public static String name() {
        long now = System.currentTimeMillis();
        if (now - readMs < 2000L) return area;
        readMs = now;
        String found = "";
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.getConnection() != null) {
                for (PlayerInfo info : mc.getConnection().getListedOnlinePlayers()) {
                    Component n = info.getTabListDisplayName();
                    if (n == null) continue;
                    String line = DropLines.stripFormatting(n.getString()).trim();
                    int i = line.indexOf("Area:");
                    if (i >= 0) {
                        found = line.substring(i + 5).trim().toLowerCase(Locale.ROOT);
                        break;
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        area = found;
        return area;
    }

    private static boolean is(String... places) {
        String a = name();
        if (a.isEmpty()) return true; // unknown: don't block
        for (String p : places) if (a.contains(p)) return true;
        return false;
    }

    /** Wiki Tiki, Titanoboa. */
    public static boolean bayou() {
        return is("backwater bayou");
    }

    /** Jawbus, Thunder, Ragnarok, Plhlegblast. */
    public static boolean crimson() {
        return is("crimson isle");
    }

    /** Yeti. */
    public static boolean winter() {
        return is("jerry's workshop", "jerry");
    }
}
