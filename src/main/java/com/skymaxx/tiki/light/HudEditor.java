package com.skymaxx.tiki.light;

import com.skymaxx.tiki.TikiGambleClient;
import com.skymaxx.tiki.config.TikiConfig;
import com.skymaxx.tiki.light.dye.DyeHud;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Light: every Light HUD on one screen ("Move all HUDs", /light edit). Drag any box, scroll over a box to
 * resize it, right-click a box to reset it, ESC when done. HUDs that are switched off are shown grey.
 */
public final class HudEditor extends Screen {
    /** One HUD: where it is, how big, how to draw it and how to move it. */
    private interface Item {
        String name();

        boolean on();

        int x(int sw);

        int y(int sh);

        int w(Font f);

        int h(Font f);

        float scale();

        void move(float fx, float fy);

        void scale(float s);

        void reset();

        void draw(GuiGraphicsExtractor ctx, Font f, int x, int y);
    }

    private final Screen parent;
    private final List<Item> items = new ArrayList<>();
    private final long opened = System.currentTimeMillis();
    private Item dragging;
    private double grabX;
    private double grabY;

    public HudEditor(Screen parent) {
        super(Component.literal("Move all HUDs"));
        this.parent = parent;
        this.items.add(this.dye());
        this.items.add(this.sack());
        this.items.add(this.line("Fishing stats", () -> cfg().fishStatsHud, HudMover.fishStats(), () -> FishStats.line(cfg(), true)));
        this.items.add(this.line("Bestiary ranking", () -> cfg().bestiaryHud, HudMover.bestiary(), Bestiary::sample));
        this.items.add(this.achievement());
    }

    private static TikiConfig cfg() {
        return TikiGambleClient.config;
    }

    private static float clampScale(float s, float max) {
        return Math.max(0.5f, Math.min(max, Math.round(s * 10f) / 10f));
    }

    // ------------------------------------------------------------------ the HUDs

    private Item dye() {
        return new Item() {
            public String name() { return "Dye HUD"; }
            public boolean on() { return cfg().dyeHudEnabled; }
            public int x(int sw) { return Math.round(cfg().dyeHudX * sw); }
            public int y(int sh) { return Math.round(cfg().dyeHudY * sh); }
            public int w(Font f) { return Math.round(DyeHud.WIDTH * cfg().dyeHudScale); }
            public int h(Font f) { return Math.round(DyeHud.height(cfg()) * cfg().dyeHudScale); }
            public float scale() { return cfg().dyeHudScale; }
            public void move(float fx, float fy) { cfg().dyeHudX = fx; cfg().dyeHudY = fy; }
            public void scale(float s) { cfg().dyeHudScale = clampScale(s, 2.0f); }
            public void reset() { cfg().dyeHudX = 0.01f; cfg().dyeHudY = 0.30f; cfg().dyeHudScale = 1.0f; }
            public void draw(GuiGraphicsExtractor ctx, Font f, int x, int y) { DyeHud.draw(ctx, f, x, y, cfg().dyeHudScale, cfg()); }
        };
    }

    private Item sack() {
        return new Item() {
            public String name() { return "Sack value"; }
            public boolean on() { return cfg().sackHudEnabled; }
            public int x(int sw) { return SackValue.boxX(cfg(), sw); }
            public int y(int sh) { return SackValue.boxY(cfg(), sh); }
            public int w(Font f) { return Math.round(SackValue.size(f)[0] * cfg().sackHudScale); }
            public int h(Font f) { return Math.round(SackValue.size(f)[1] * cfg().sackHudScale); }
            public float scale() { return cfg().sackHudScale; }
            public void move(float fx, float fy) { cfg().sackHudX = fx; cfg().sackHudY = fy; }
            public void scale(float s) { cfg().sackHudScale = clampScale(s, 3.0f); }
            public void reset() { cfg().sackHudX = -1f; cfg().sackHudY = -1f; cfg().sackHudScale = 1.0f; }
            public void draw(GuiGraphicsExtractor ctx, Font f, int x, int y) {
                double v = SackValue.total();
                SackValue.draw(ctx, f, x, y, cfg().sackHudScale, v < 0 ? 128450300 : v, 0, "TEXT".equals(cfg().sackHudStyle), !"INSTA_SELL".equals(cfg().sackPriceMode));
            }
        };
    }

    private Item line(String name, BooleanSupplier on, HudMover.Spot spot, java.util.function.Supplier<String> text) {
        return new Item() {
            public String name() { return name; }
            public boolean on() { return on.getAsBoolean(); }
            public int x(int sw) { return spot.x() < 0 ? spot.defaultX(sw) : Math.round(spot.x() * sw); }
            public int y(int sh) { return spot.y() < 0 ? spot.defaultY(sh) : Math.round(spot.y() * sh); }
            public int w(Font f) { return Math.round(Bestiary.size(f, text.get())[0] * spot.scale()); }
            public int h(Font f) { return Math.round(Bestiary.size(f, text.get())[1] * spot.scale()); }
            public float scale() { return spot.scale(); }
            public void move(float fx, float fy) { spot.set(fx, fy, spot.scale()); }
            public void scale(float s) { spot.set(spot.x(), spot.y(), clampScale(s, 3.0f)); }
            public void reset() { spot.set(-1f, -1f, 1f); }
            public void draw(GuiGraphicsExtractor ctx, Font f, int x, int y) { Bestiary.draw(ctx, f, x, y, spot.scale(), text.get()); }
        };
    }

    private Item achievement() {
        return new Item() {
            public String name() { return "Achievement pop-up"; }
            public boolean on() { return cfg().lightAchievementFx; }
            public int x(int sw) { return AchievementPopup.boxX(cfg(), sw); }
            public int y(int sh) { return AchievementPopup.boxY(cfg(), sh); }
            public int w(Font f) { return Math.round(AchievementPopup.W * cfg().achPopupScale); }
            public int h(Font f) { return Math.round(AchievementPopup.H * cfg().achPopupScale); }
            public float scale() { return cfg().achPopupScale; }
            public void move(float fx, float fy) { cfg().achPopupX = fx; cfg().achPopupY = fy; }
            public void scale(float s) { cfg().achPopupScale = clampScale(s, 2.0f); }
            public void reset() { cfg().achPopupX = -1f; cfg().achPopupY = -1f; cfg().achPopupScale = 1.0f; }
            public void draw(GuiGraphicsExtractor ctx, Font f, int x, int y) {
                long t = 400L + (System.currentTimeMillis() - HudEditor.this.opened) % 3000L;
                AchievementPopup.draw(ctx, f, x, y, cfg().achPopupScale, t, "Ten Million Club", "");
            }
        };
    }

    // ------------------------------------------------------------------ screen

    private Item at(double mx, double my) {
        for (int i = this.items.size() - 1; i >= 0; i--) {
            Item it = this.items.get(i);
            int x = it.x(this.width), y = it.y(this.height);
            if (mx >= x && mx <= x + it.w(this.font) && my >= y && my <= y + it.h(this.font)) return it;
        }
        return null;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float partial) {
        ctx.fill(0, 0, this.width, this.height, 0x60000000);
        ctx.centeredText(this.font, Component.literal("§dDrag any box §7· scroll over a box to resize §7· right-click resets it §7· ESC when done"), this.width / 2, 12, -1);
        Item hover = this.dragging != null ? this.dragging : this.at(mouseX, mouseY);
        for (Item it : this.items) {
            int x = it.x(this.width), y = it.y(this.height), w = it.w(this.font), h = it.h(this.font);
            try {
                it.draw(ctx, this.font, x, y);
            } catch (Throwable ignored) {
            }
            if (!it.on()) ctx.fill(x, y, x + w, y + h, 0x90000000);
            int col = it == hover ? 0xFFFFD24A : it.on() ? 0xFFFF8CC8 : 0xFF6A6A6A;
            ctx.outline(x - 1, y - 1, w + 2, h + 2, col);
            String label = (it.on() ? "§f" : "§8") + it.name() + (it.on() ? "" : " (off)")
                + (it == hover ? " §8" + Math.round(it.scale() * 100) + "%" : "");
            int ly = y - 10 < 0 ? y + h + 2 : y - 10;
            ctx.text(this.font, Component.literal(label), x, ly, -1);
        }
        super.extractRenderState(ctx, mouseX, mouseY, partial);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        Item it = this.at(event.x(), event.y());
        if (it != null && event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_RIGHT) {
            it.reset();
            save();
            return true;
        }
        if (it != null && event.button() == com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) {
            this.dragging = it;
            this.grabX = event.x() - it.x(this.width);
            this.grabY = event.y() - it.y(this.height);
            return true;
        }
        return super.mouseClicked(event, doubled);
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (this.dragging != null) {
            Item it = this.dragging;
            double nx = Math.max(0, Math.min(this.width - it.w(this.font), event.x() - this.grabX));
            double ny = Math.max(0, Math.min(this.height - it.h(this.font), event.y() - this.grabY));
            it.move((float) (nx / this.width), (float) (ny / this.height));
            return true;
        }
        return super.mouseDragged(event, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (this.dragging != null) {
            this.dragging = null;
            save();
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        Item it = this.at(mouseX, mouseY);
        if (it == null) return false;
        it.scale(it.scale() + (float) scrollY * 0.1f);
        save();
        return true;
    }

    private static void save() {
        if (cfg() != null) cfg().save();
    }

    @Override
    public void onClose() {
        save();
        if (this.minecraft != null) this.minecraft.gui.setScreen(this.parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
