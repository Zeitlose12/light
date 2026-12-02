package com.skymaxx.tiki.light.cosmetic;

import com.skymaxx.tiki.TikiGambleClient;
import java.util.Locale;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;

/**
 * Light: test cosmetics - wings, glint skin and a petal aura, only on yourself and only until you restart.
 * /light testcosmetic wings [black|white|abyss|ember|frost], glint, petals [cherry|snow|ash|soul|spore], off.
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
    public static int petals = -1;
    private static int tick;

    private TestCosmetics() {
    }

    public static boolean any() {
        return wings >= 0 || glint || petals >= 0;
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
            case "petals", "aura" -> {
                petals = index(PETALS, variant, petals < 0 ? 0 : petals);
                TikiGambleClient.chat("§d[Light] §7Test aura: §f" + PETALS[petals] + " §8(" + String.join(", ", PETALS) + ")");
            }
            case "off" -> {
                wings = -1;
                glint = false;
                petals = -1;
                TikiGambleClient.chat("§d[Light] §7Test cosmetics off.");
            }
            default -> TikiGambleClient.chat("§d[Light] §7/light testcosmetic wings|glint|petals|off §8[variant] - only you see them, until restart");
        }
        return 1;
    }

    /** Petal aura: a few of Minecraft's own particles drifting around you. */
    public static void tick(Minecraft mc) {
        if (petals < 0 || mc.player == null || mc.level == null || mc.isPaused()) return;
        if (++tick % 4 != 0) return;
        RandomSource r = mc.player.getRandom();
        boolean firstPerson = mc.options.getCameraType() == CameraType.FIRST_PERSON;
        ParticleOptions p = switch (petals) {
            case 1 -> ParticleTypes.SNOWFLAKE;
            case 2 -> ParticleTypes.WHITE_ASH;
            case 3 -> ParticleTypes.SOUL_FIRE_FLAME;
            case 4 -> ParticleTypes.SPORE_BLOSSOM_AIR;
            default -> ParticleTypes.CHERRY_LEAVES;
        };
        double a = r.nextDouble() * Math.PI * 2;
        double rad = 0.55 + r.nextDouble() * 0.35;
        double x = mc.player.getX() + Math.cos(a) * rad;
        double z = mc.player.getZ() + Math.sin(a) * rad;
        double y = mc.player.getY() + 0.2 + r.nextDouble() * 1.9;
        if (firstPerson) {
            // never right in front of your eyes: only behind and beside you
            double look = Math.toRadians(mc.player.getYRot() + 90);
            double dx = Math.cos(a) - Math.cos(look), dz = Math.sin(a) - Math.sin(look);
            if (dx * dx + dz * dz < 1.2) return;
        }
        double vy = petals == 3 ? 0.01 : petals == 0 ? -0.02 : 0.0;
        mc.level.addParticle(p, x, y, z, 0.0, vy, 0.0);
    }
}
