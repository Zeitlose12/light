package com.skymaxx.tiki.light.cosmetic;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;

/**
 * Light: draws the cosmetics on players - feathered wings (textured quads, three feather rows, slow flap) and the
 * glint skin (Minecraft's own enchantment glint over the player model). For now only on yourself (test).
 */
public final class CosmeticLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier FEATHER = Identifier.fromNamespaceAndPath("light", "textures/entity/cosmetic/feather.png");

    public CosmeticLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent) {
        super(parent);
    }

    private static boolean mine(AvatarRenderState s) {
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && s.id == mc.player.getId();
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState s, float yRot, float xRot) {
        if (s.isInvisible || !mine(s) || !TestCosmetics.any()) return;
        try {
            if (TestCosmetics.glint) {
                out.submitModel(this.getParentModel(), s, pose, RenderTypes.entityGlint(), light, OverlayTexture.NO_OVERLAY, s.outlineColor, null);
            }
            if (TestCosmetics.wings >= 0 && s.fallFlyingTimeInTicks <= 0) wings(pose, out, light, s, TestCosmetics.wings);
        } catch (Throwable ignored) {
        }
    }

    // ------------------------------------------------------------------ wings

    /** One feather: where it sits on the wing (0 = shoulder, 1 = tip), its angle, length and width (blocks). */
    private record Feather(float at, float angle, float length, float width, int row) {
    }

    private static final Feather[] FEATHERS = build();

    private static Feather[] build() {
        java.util.List<Feather> f = new java.util.ArrayList<>();
        // primaries: long, at the outer half, fanning out
        for (int i = 0; i < 7; i++) f.add(new Feather(0.45f + i * 0.09f, 100f - i * 9f, 0.62f + i * 0.04f, 0.16f, 2));
        // secondaries: medium, along the inner half
        for (int i = 0; i < 6; i++) f.add(new Feather(0.05f + i * 0.08f, 95f + i * 1.5f, 0.50f + i * 0.02f, 0.15f, 1));
        // coverts: short, on top
        for (int i = 0; i < 8; i++) f.add(new Feather(0.04f + i * 0.11f, 98f - i * 4f, 0.26f, 0.13f, 0));
        return f.toArray(new Feather[0]);
    }

    private void wings(PoseStack pose, SubmitNodeCollector out, int light, AvatarRenderState s, int variant) {
        int[] tint = TestCosmetics.WING_TINT[Math.floorMod(variant, TestCosmetics.WING_TINT.length)];
        float moving = Math.min(1f, s.walkAnimationSpeed * 2.2f);
        float flap = (float) Math.sin(s.ageInTicks * (0.10f + 0.10f * moving)) * (0.10f + 0.22f * moving);
        RenderType type = RenderTypes.entityCutout(FEATHER);
        for (int side = -1; side <= 1; side += 2) {
            pose.pushPose();
            this.getParentModel().body.translateAndRotate(pose);
            // shoulder blades, just behind the back (model space: y down, +z = back)
            pose.translate(side * 0.10f, 0.12f, 0.16f);
            pose.mulPose(com.mojang.math.Axis.YP.rotation(-side * (0.55f + flap)));
            pose.mulPose(com.mojang.math.Axis.ZP.rotation(side * (-0.30f - flap * 0.4f)));
            final int sd = side;
            out.submitCustomGeometry(pose, type, (p, vc) -> {
                // wing arm: from the shoulder outwards and a bit up; feathers hang from it
                for (Feather f : FEATHERS) {
                    float ax = sd * f.at() * 0.95f;
                    float ay = -f.at() * 0.38f;
                    float az = f.row() * 0.012f; // rows sit slightly on top of each other
                    double a = Math.toRadians(f.angle());
                    float dx = (float) (Math.cos(a) * f.length()) * sd;
                    float dy = (float) (Math.sin(a) * f.length());
                    int col = f.row() == 2 ? tint[1] : f.row() == 1 ? mix(tint[0], tint[1], 0.5f) : tint[0];
                    quad(p, vc, ax, ay, az, dx, dy, f.width(), col, light);
                }
            });
            pose.popPose();
        }
    }

    private static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t);
        int g = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t);
        int bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | r << 16 | g << 8 | bl;
    }

    /** A feather quad from (x,y,z) along (dx,dy) with the given width, both sides drawn (cutout, no culling). */
    private static void quad(PoseStack.Pose p, VertexConsumer vc, float x, float y, float z, float dx, float dy, float w, int color, int light) {
        float len = (float) Math.sqrt(dx * dx + dy * dy);
        if (len < 1e-4f) return;
        float nx = -dy / len * w * 0.5f, ny = dx / len * w * 0.5f;
        v(p, vc, x - nx, y - ny, z, 0f, 0f, color, light);
        v(p, vc, x + nx, y + ny, z, 1f, 0f, color, light);
        v(p, vc, x + dx + nx, y + dy + ny, z, 1f, 1f, color, light);
        v(p, vc, x + dx - nx, y + dy - ny, z, 0f, 1f, color, light);
    }

    private static void v(PoseStack.Pose p, VertexConsumer vc, float x, float y, float z, float u, float v, int color, int light) {
        vc.addVertex(p, x, y, z).setColor(color).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(p, 0f, 0f, 1f);
    }
}
