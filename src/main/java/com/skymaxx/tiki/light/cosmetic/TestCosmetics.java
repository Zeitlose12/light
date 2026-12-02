package com.skymaxx.tiki.light.cosmetic;

import com.skymaxx.tiki.TikiGambleClient;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;

/**
 * Light: test cosmetics - wings, glint skin and a petal aura, only on yourself and only until you restart.
 * /light testcosmetic wings [black|white|abyss|ember|frost], glint, aura [cherry|snow|ash|soul|spore],
 * amount <4-40>, speed <0.2-5>, off.
 * Low cost on purpose: the wings are a few textured quads, the glint is Minecraft's own enchantment glint, the
 * aura uses Minecraft's own particles (a few per second).
 */
public final class TestCosmetics {
    public static final String[] WINGS = {"black", "white", "abyss", "ember", "frost"};
    /** Wing tint per variant: inner rows, outer rows. */
    static final int[][] WING_TINT = {
        {0xFF2B2433, 0xFF4A3A5C},
        {0xFFF2F0F5, 0xFFD8D4E4},
        {0xFF1E4C7A, 0xFF3FA0D0},
        {0xFF7A2A12, 0xFFFF8A3A},
        {0xFF8FC8E8, 0xFFE8F6FF}};
    public static final String[] PETALS = {"cherry", "snow", "ash", "soul", "spore"};

    public static int wings = -1;
    public static boolean glint;
    /** Aura variant (-1 = off), how many petals spiral around you, how fast (1 = normal). */
    public static int aura = -1;
    public static int amount = 14;
    public static float speed = 1.6f;
    private static int tick;

    private TestCosmetics() {
    }

    public static boolean any() {
        return wings >= 0 || glint || aura >= 0;
    }

    private static int index(String[] all, String v, int def) {
        if (v == null || v.isBlank()) return def;
        for (int i = 0; i < all.length; i++) if (all[i].equalsIgnoreCase(v.trim())) return i;
        return def;
    }

    /** /light testcosmetic <what> [variant] */
    public static int command(String what, String variant) {
        String w = what == null ? "" : what.toLowerCase(Locale.ROOT).trim();
        switch (w) {
            case "wings" -> {
                wings = index(WINGS, variant, wings < 0 ? 0 : wings);
                TikiGambleClient.chat("§d[Light] §7Test wings: §f" + WINGS[wings] + " §8(" + String.join(", ", WINGS) + ") - press F5 to look");
            }
            case "glint" -> {
                glint = !glint;
                TikiGambleClient.chat("§d[Light] §7Test glint skin: " + (glint ? "§aon" : "§coff") + " §8- press F5 to look");
            }
            case "aura", "petals" -> {
                aura = index(PETALS, variant, aura < 0 ? 0 : aura);
                TikiGambleClient.chat("\u00a7d[Light] \u00a77Test aura: \u00a7f" + PETALS[aura] + " \u00a78(" + String.join(", ", PETALS) + ") \u00b7 amount " + amount + " \u00b7 speed " + speed);
            }
            case "amount" -> {
                try {
                    amount = Math.max(4, Math.min(40, Integer.parseInt(variant.trim())));
                } catch (Exception e) {
                    amount = 14;
                }
                TikiGambleClient.chat("\u00a7d[Light] \u00a77Aura amount: \u00a7f" + amount + " \u00a78(4-40)");
            }
            case "speed" -> {
                try {
                    speed = Math.max(0.2f, Math.min(5f, Float.parseFloat(variant.trim().replace(',', '.'))));
                } catch (Exception e) {
                    speed = 1.6f;
                }
                TikiGambleClient.chat("\u00a7d[Light] \u00a77Aura speed: \u00a7f" + speed + " \u00a78(0.2-5)");
            }
            case "off" -> {
                wings = -1;
                glint = false;
                aura = -1;
                TikiGambleClient.chat("§d[Light] §7Test cosmetics off.");
            }
            default -> TikiGambleClient.chat("§d[Light] §7/light testcosmetic wings|glint|aura|amount|speed|off §8[variant] - only you see them, until restart");
        }
        return 1;
    }

    /** Trail while you walk: a few of Minecraft's own particles stay behind you and fade slowly. */
    public static void tick(Minecraft mc) {
        if (aura < 0 || mc.player == null || mc.level == null || mc.isPaused()) return;
        double mx = mc.player.getX() - mc.player.xo, mz = mc.player.getZ() - mc.player.zo;
        if (mx * mx + mz * mz < 0.0025) return; // standing: only the spiral
        if (++tick % 2 != 0) return;
        RandomSource r = mc.player.getRandom();
        ParticleOptions p = switch (aura) {
            case 1 -> ParticleTypes.SNOWFLAKE;
            case 2 -> ParticleTypes.WHITE_ASH;
            case 3 -> ParticleTypes.SOUL_FIRE_FLAME;
            case 4 -> ParticleTypes.SPORE_BLOSSOM_AIR;
            default -> ParticleTypes.CHERRY_LEAVES;
        };
        double x = mc.player.getX() - mx * 2 + (r.nextDouble() - 0.5) * 0.6;
        double z = mc.player.getZ() - mz * 2 + (r.nextDouble() - 0.5) * 0.6;
        double y = mc.player.getY() + 0.2 + r.nextDouble() * 1.4;
        double vy = aura == 3 ? 0.01 : 0.0;
        mc.level.addParticle(p, x, y, z, 0.0, vy, 0.0);
    }
}
