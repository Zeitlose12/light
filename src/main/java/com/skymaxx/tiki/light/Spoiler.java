package com.skymaxx.tiki.light;

import com.skymaxx.tiki.TikiGambleClient;
import com.skymaxx.tiki.detect.DropLines;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * Light: spoiler protection for every gambling animation (Wiki Tiki, Titanoboa and the Light scenes).
 * <ul>
 *   <li>While an animation is armed or running, chat, titles and the action bar are hidden at once (no fade-out
 *       in which a drop message could still be read).</li>
 *   <li>A drop message that arrives while you fish (yours, a party member's, or one another mod writes) hides
 *       chat and titles for a moment, so a drop that comes a few ticks before the animation starts is not seen.
 *       If no animation follows, the chat simply shows again.</li>
 *   <li>The Light Crew banner and pop-ups wait until the animation is over ({@link #blocking()}).</li>
 * </ul>
 * Only what Light draws is changed; nothing is sent or clicked.
 */
public final class Spoiler {
    /** How long chat stays hidden after a drop message, waiting for the animation to start. */
    private static final long HOLD_MS = 2_500L;
    private static volatile long holdUntil;

    private Spoiler() {
    }

    /** A gambling animation is armed (mob almost dead) or running. */
    public static boolean animating() {
        try {
            if (TikiGambleClient.animationOwnsScreen()) return true;
        } catch (Throwable ignored) {
        }
        try {
            return LavaScene.ownsScreen();
        } catch (Throwable ignored) {
            return false;
        }
    }

    /** Chat, titles and the action bar stay hidden right now. */
    public static boolean hidesChat() {
        return animating() || System.currentTimeMillis() < holdUntil;
    }

    /** Banners and pop-ups wait. */
    public static boolean blocking() {
        return hidesChat();
    }

    /** Every chat line (straight from the packet, before other mods change it). */
    public static void onChat(Component message, boolean overlay) {
        if (message == null) return;
        try {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || !FishStats.fishedRecently(mc, 180_000L)) return;
            String t = DropLines.stripFormatting(message.getString()).trim();
            String l = t.toLowerCase(Locale.ROOT);
            boolean drop = l.contains("drop!") || l.startsWith("wow!") || l.contains("rng meter")
                || (l.startsWith("party >") || l.startsWith("guild >") || l.startsWith("co-op >")) && LavaPrices.boardDropIn(t) != null;
            if (drop) holdUntil = System.currentTimeMillis() + HOLD_MS;
        } catch (Throwable ignored) {
        }
    }
}
