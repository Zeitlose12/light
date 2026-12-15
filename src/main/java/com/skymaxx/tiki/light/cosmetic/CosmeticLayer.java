package com.skymaxx.tiki.light.cosmetic;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.skymaxx.tiki.TikiGambleClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/**
 * Light: draws the cosmetics on players - feathered wings (a real model, like the elytra), the glint skin
 * (Minecraft's own enchantment glint over the player) and the aura (petals spiralling from the feet up to the head
 * around you) - yours, and those of other Light users near you (from Light's server).
 */
public final class CosmeticLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier WINGS = Identifier.fromNamespaceAndPath("light", "textures/entity/cosmetic/wings.png");
    private static boolean warned;

    public CosmeticLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    /** Whose look: yours (config) or another Light user's (Light's server), or null. */
    private static Look lookOf(AvatarRenderState s) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return null;
        if (s.id == mc.player.getId()) return Look.local();
        com.skymaxx.tiki.config.TikiConfig c = TikiGambleClient.config;
        if (c == null || !c.cosShowOthers) return null;
        double range = Math.max(4, c.cosRange);
        if (s.distanceToCameraSq > range * range) return null;
        net.minecraft.world.entity.Entity e = mc.level.getEntity(s.id);
        if (!(e instanceof net.minecraft.world.entity.player.Player p)) return null;
        return com.skymaxx.tiki.light.CrewLive.cosmetic(com.skymaxx.tiki.light.Crew.key(p.getUUID()));
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState s, float yRot, float xRot) {
        if (s.isInvisible) return;
        Look look = lookOf(s);
        if (look == null || !look.any()) return;
        try {
            if (look.glint) {
                out.submitModel(this.getParentModel(), s, pose, RenderTypes.armorCutoutNoCullGlint(s.skin.body().texturePath()), light, OverlayTexture.NO_OVERLAY, -1, null, s.outlineColor);
            }
            if (look.wings >= 0 && !s.isFallFlying) wings(pose, out, light, s, look);
            if (look.aura >= 0) aura(pose, out, light, s, look);
        } catch (Throwable t) {
            if (!warned) {
                warned = true;
                TikiGambleClient.LOGGER.warn("[Light] cosmetic layer failed", t);
            }
        }
    }

    // ------------------------------------------------------------------ wings

    /**
     * Feathered wings, drawn the same way as the aura (textured quads): per side a wing bone behind the shoulder
     * blades, swept back and lifted, flapping slowly; 21 pixel feathers in three rows hang from its arm.
     */
    private void wings(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState s, Look look) {
        int variant = look.wings;
        float moving = Math.min(1f, s.walkAnimationSpeed * 2.2f);
        float flap = (float) Math.sin(s.ageInTicks * (0.10f + 0.10f * moving) * look.wingSpeed) * (0.10f + 0.22f * moving);
        float v0 = Math.floorMod(variant, Look.WINGS.length) * 12f / 64f, v1 = v0 + 12f / 64f;
        float[][] feathers = WingModel.FEATHERS;
        for (int side = -1; side <= 1; side += 2) {
            final int sd = side;
            pose.pushPose();
            this.getParentModel().body.translateAndRotate(pose);
            pose.translate(side * 1.0f / 16f, 1.5f / 16f, 2.4f / 16f);
            pose.rotate(com.mojang.math.Axis.YP.rotation(-side * (0.95f + flap)));   // swept well back
            pose.rotate(com.mojang.math.Axis.ZP.rotation(side * (-0.45f - flap * 0.4f))); // tips up
            pose.rotate(com.mojang.math.Axis.XP.rotation(0.20f));
            pose.scale(0.58f * look.wingSize, 0.58f * look.wingSize, 0.58f * look.wingSize);
            out.submitCustomGeometry(pose, RenderTypes.entityCutout(WINGS), (p, vc) -> {
                for (float[] f : feathers) {
                    int row = (int) f[0];
                    float at = f[1], fan = -sd * f[2], len = 12f * f[3];
                    float px = sd * at * 15f, py = -at * 6f, pz = row * 0.18f;
                    float c = (float) Math.cos(fan), sn = (float) Math.sin(fan);
                    float u0 = row * 8f / 32f, u1 = (row * 8f + 4f) / 32f;
                    // corners in feather space (x across, y along), rotated by the fan angle, in pixels
                    float[][] q = {{-2f, 0f}, {2f, 0f}, {2f, len}, {-2f, len}};
                    float[][] uv = {{u0, v0}, {u1, v0}, {u1, v1}, {u0, v1}};
                    for (int k = 0; k < 4; k++) {
                        float x = q[k][0] * c - q[k][1] * sn + px;
                        float y = q[k][0] * sn + q[k][1] * c + py;
                        vc.addVertex(p, x / 16f, y / 16f, pz / 16f).setColor(-1).setUv(uv[k][0], uv[k][1])
                            .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0f, 0f, 1f);
                    }
                }
            });
            pose.popPose();
        }
    }

    // ------------------------------------------------------------------ aura

    private static final String[][] AURA_TEX = {
        {"cherry_0", "cherry_3", "cherry_6", "cherry_9"},
        {"pale_oak_0", "pale_oak_3", "pale_oak_6", "pale_oak_9"},
        {"flame"},
        {"soul_fire_flame"},
        {"glow"}};

    /** Petals spiral from your feet up to your head around you, then start again at the feet. */
    private void aura(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState s, Look look) {
        int v = Math.floorMod(look.aura, AURA_TEX.length);
        String[] tex = AURA_TEX[v];
        int n = look.auraAmount;
        float speed = look.auraSpeed;
        float t = s.ageInTicks;
        boolean glow = v >= 2;
        int lit = glow ? 0xF000F0 : light;
        for (int k = 0; k < tex.length; k++) {
            final int kk = k;
            Identifier id = Identifier.fromNamespaceAndPath("minecraft", "textures/particle/" + tex[k] + ".png");
            out.submitCustomGeometry(pose, RenderTypes.entityCutout(id), (p, vc) -> {
                for (int i = kk; i < n; i += tex.length) {
                    float phase = i / (float) n;
                    float up = (t * 0.006f * speed + phase) % 1f;            // 0 = feet, 1 = above the head
                    float ang = (float) (phase * Math.PI * 2 + t * 0.06f * speed + up * Math.PI * 2);
                    float r = 0.55f + 0.08f * (float) Math.sin(t * 0.05f + i);
                    float x = (float) Math.cos(ang) * r;
                    float z = (float) Math.sin(ang) * r;
                    float y = 1.5f - up * 1.85f;                              // model space: y down, feet at 1.5
                    float size = 0.075f * (up > 0.85f ? (1f - up) / 0.15f : up < 0.08f ? up / 0.08f : 1f); // fade in/out
                    petal(p, vc, x, y, z, ang + t * 0.08f * speed + i, size, lit);
                }
            });
        }
    }

    /** A small spinning square petal, both sides drawn. */
    private static void petal(PoseStack.Pose p, VertexConsumer vc, float x, float y, float z, float spin, float h, int light) {
        if (h <= 0.001f) return;
        float c = (float) Math.cos(spin) * h, sn = (float) Math.sin(spin) * h;
        v(p, vc, x - c, y - h, z - sn, 0f, 0f, light);
        v(p, vc, x + c, y - h, z + sn, 1f, 0f, light);
        v(p, vc, x + c, y + h, z + sn, 1f, 1f, light);
        v(p, vc, x - c, y + h, z - sn, 0f, 1f, light);
    }

    private static void v(PoseStack.Pose p, VertexConsumer vc, float x, float y, float z, float u, float v, int light) {
        vc.addVertex(p, x, y, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0f, 1f, 0f);
    }
}
