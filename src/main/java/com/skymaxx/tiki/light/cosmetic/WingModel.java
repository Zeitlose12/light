package com.skymaxx.tiki.light.cosmetic;

import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;

/**
 * Light: feathered wings as a real model (like the elytra): two wing bones, each with 21 flat feathers in three
 * rows (coverts, secondaries, primaries). Pixel textures from wings.png, one row of the texture per colour variant.
 * Units are model pixels (1/16 block), y points down.
 */
public final class WingModel extends Model<AvatarRenderState> {
    /** {row, position along the arm 0..1, fan angle (rad), length scale} */
    static final float[][] FEATHERS = build();
    private final ModelPart[] wing = new ModelPart[2];
    private final ModelPart[][] feather = new ModelPart[2][FEATHERS.length];

    private static float[][] build() {
        java.util.List<float[]> f = new java.util.ArrayList<>();
        // fewer, more spread feathers so single feathers stay visible
        for (int i = 0; i < 6; i++) f.add(new float[]{2, 0.50f + i * 0.10f, 0.15f + i * 0.20f, 1.00f + i * 0.08f}); // primaries
        for (int i = 0; i < 5; i++) f.add(new float[]{1, 0.08f + i * 0.09f, 0.05f + i * 0.04f, 0.80f}); // secondaries
        for (int i = 0; i < 6; i++) f.add(new float[]{0, 0.05f + i * 0.16f, 0.08f + i * 0.08f, 0.42f}); // coverts
        return f.toArray(new float[0][]);
    }

    private WingModel(ModelPart root) {
        super(root, RenderTypes::entityCutout);
        for (int s = 0; s < 2; s++) {
            this.wing[s] = root.getChild("wing" + s);
            for (int i = 0; i < FEATHERS.length; i++) this.feather[s][i] = this.wing[s].getChild("f" + i);
        }
    }

    /** One model per colour variant (the variant only changes which texture row the feathers use). */
    public static WingModel create(int variant) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        for (int s = 0; s < 2; s++) {
            int side = s == 0 ? -1 : 1;
            PartDefinition w = root.addOrReplaceChild("wing" + s, CubeListBuilder.create(), PartPose.offset(side * 1.5f, 2.5f, 2.6f));
            for (int i = 0; i < FEATHERS.length; i++) {
                float[] f = FEATHERS[i];
                int row = (int) f[0];
                float at = f[1];
                // feathers hang from the wing arm, which goes outwards and up
                float px = side * at * 15f;
                float py = -at * 6f;
                float pz = row * 0.18f;
                w.addOrReplaceChild("f" + i,
                    CubeListBuilder.create().texOffs(row * 8, variant * 12).addBox(-2f, 0f, 0f, 4f, 12f, 0f),
                    PartPose.offsetAndRotation(px, py, pz, 0f, 0f, -side * f[2]));
            }
        }
        return new WingModel(LayerDefinition.create(mesh, 32, 64).bakeRoot());
    }

    @Override
    public void setupAnim(AvatarRenderState s) {
        super.setupAnim(s);
        float moving = Math.min(1f, s.walkAnimationSpeed * 2.2f);
        float flap = (float) Math.sin(s.ageInTicks * (0.10f + 0.10f * moving)) * (0.10f + 0.22f * moving);
        for (int k = 0; k < 2; k++) {
            int side = k == 0 ? -1 : 1;
            ModelPart w = this.wing[k];
            w.yRot = -side * (0.55f + flap);   // swept back
            w.zRot = side * (-0.30f - flap * 0.4f); // lifted
            w.xRot = 0.10f;
            for (int i = 0; i < FEATHERS.length; i++) {
                ModelPart f = this.feather[k][i];
                f.xScale = 1f;
                f.yScale = FEATHERS[i][3];
                f.zScale = 1f;
            }
        }
    }
}
