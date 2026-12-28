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
 * Light: draws the cosmetics on players - the glint skin
 * (Minecraft's own enchantment glint over the player) and the aura (petals spiralling from the feet up to the head
 * around you) - yours, and those of other Light users near you (from Light's server).
 */
public final class CosmeticLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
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
            if (look.aura >= 0) aura(pose, out, light, s, look);
        } catch (Throwable t) {
            if (!warned) {
                warned = true;
                TikiGambleClient.LOGGER.warn("[Light] cosmetic layer failed", t);
            }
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
