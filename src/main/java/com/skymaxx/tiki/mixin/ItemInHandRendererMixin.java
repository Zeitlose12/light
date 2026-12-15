package com.skymaxx.tiki.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import com.skymaxx.tiki.TikiGambleClient;
import net.minecraft.client.renderer.FirstPersonHandsAndItemsRenderer;
import net.minecraft.client.renderer.state.level.FirstPersonHandsAndItemsRenderState;
import net.minecraft.client.renderer.state.level.PlayerRenderState;
import net.minecraft.client.renderer.SubmitNodeCollector;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value={FirstPersonHandsAndItemsRenderer.class})
public class ItemInHandRendererMixin {
    @Inject(method={"submitHandsWithItems"}, at={@At(value="HEAD")}, cancellable=true)
    private void skymaxx$hideWhileTotemShows(float partialTick, PoseStack poseStack, SubmitNodeCollector collector, PlayerRenderState player, FirstPersonHandsAndItemsRenderState hands, CallbackInfo ci) {
        if (TikiGambleClient.animationOwnsScreen()) {
            ci.cancel();
        }
    }
}

