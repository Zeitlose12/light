package com.skymaxx.tiki.light.cosmetic;

import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;

/** Light: while you walk with an aura on, a few of Minecraft's own particles stay behind you and fade slowly. */
public final class Trail {
    private static int tick;

    private Trail() {
    }

    public static void tick(Minecraft mc) {
        if (mc.player == null || mc.level == null || mc.isPaused()) return;
        Look look = Look.local();
        if (look.aura < 0) return;
        double mx = mc.player.getX() - mc.player.xo, mz = mc.player.getZ() - mc.player.zo;
        if (mx * mx + mz * mz < 0.0025) return; // standing: only the spiral
        if (++tick % 2 != 0) return;
        RandomSource r = mc.player.getRandom();
        ParticleOptions p = switch (look.aura) {
            case 1 -> ParticleTypes.SNOWFLAKE;
            case 2 -> ParticleTypes.WHITE_ASH;
            case 3 -> ParticleTypes.SOUL_FIRE_FLAME;
            case 4 -> ParticleTypes.SPORE_BLOSSOM_AIR;
            default -> ParticleTypes.CHERRY_LEAVES;
        };
        double x = mc.player.getX() - mx * 2 + (r.nextDouble() - 0.5) * 0.6;
        double z = mc.player.getZ() - mz * 2 + (r.nextDouble() - 0.5) * 0.6;
        double y = mc.player.getY() + 0.2 + r.nextDouble() * 1.4;
        mc.level.addParticle(p, x, y, z, 0.0, look.aura == 3 ? 0.01 : 0.0, 0.0);
    }
}
