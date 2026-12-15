package com.skymaxx.tiki.light.cosmetic;

import com.skymaxx.tiki.TikiGambleClient;
import com.skymaxx.tiki.config.TikiConfig;
import com.skymaxx.tiki.light.Crew;
import com.skymaxx.tiki.light.CrewLive;
import com.skymaxx.tiki.light.Theme;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.joml.Matrix3x2fStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Light: the Cosmetics window. Left: the slots (wings, aura, glint skin, line, bobber). Middle: you, live, with
 * your cosmetics - drag to turn. Right: the variants of the slot and its sliders. Everything is saved at once and
 * shared with other Light users through Light's server a few seconds later.
 */
public final class CosmeticsScreen extends Screen {
    private static final String[] SLOTS = {"Wings", "Aura", "Glint skin", "Line", "Bobber"};
    private static final Identifier WINGS_TEX = Identifier.fromNamespaceAndPath("light", "textures/entity/cosmetic/wings.png");
    private static final String[] AURA_ICON = {"cherry_0", "pale_oak_0", "flame", "soul_fire_flame", "glow"};
    private static final int TILE = 30;
    private static final int GAP = 5;

    private final Screen parent;
    private static int slot;
    private static float yaw = 160f;
    private boolean turning;
    private double lastX;
    private int draggingSlider = -1;
    private int x0, y0, x1, y1, colL, colR;

    /** A slider: label, min, max, step, current value getter/setter. */
    private record Slider(String label, float min, float max, float step, java.util.function.Supplier<Float> get, java.util.function.Consumer<Float> set) {
    }

    private record Tile(int x, int y, int value) {
    }

    private final List<Tile> tiles = new ArrayList<>();
    private final List<int[]> sliderBoxes = new ArrayList<>();
    private int showOthersY;
    private int deleteY;
    private long deleteArmed;

    public CosmeticsScreen(Screen parent) {
        super(Component.literal("Light Cosmetics"));
        this.parent = parent;
    }

    private static TikiConfig cfg() {
        return TikiGambleClient.config;
    }

    private static Theme T() {
        return Theme.menu();
    }

    private static void changed() {
        TikiConfig c = cfg();
        if (c != null) c.save();
        CrewLive.changed();
    }

    // ------------------------------------------------------------------ what each slot offers

    private static int count(int s) {
        return switch (s) {
            case 0 -> Look.WINGS.length + 1;
            case 1 -> Look.AURAS.length + 1;
            case 2 -> 2;
            case 3 -> Crew.LINES.length;
            default -> Crew.BOBBERS.length;
        };
    }

    private static String name(int s, int i) {
        return switch (s) {
            case 0 -> i == 0 ? "None" : Look.WINGS[i - 1];
            case 1 -> i == 0 ? "None" : Look.AURAS[i - 1];
            case 2 -> i == 0 ? "Off" : "Purple glint";
            case 3 -> Crew.LINES[i];
            default -> Crew.BOBBERS[i];
        };
    }

    private static int selected(int s) {
        TikiConfig c = cfg();
        if (c == null) return 0;
        return switch (s) {
            case 0 -> c.cosWings + 1;
            case 1 -> c.cosAura + 1;
            case 2 -> c.cosGlint ? 1 : 0;
            case 3 -> c.crewLine;
            default -> c.crewBobber;
        };
    }

    private static boolean locked(int s, int i) {
        return (s == 3 || s == 4) && i > 0 && !Crew.isLocalCrew();
    }

    private static void pick(int s, int i) {
        TikiConfig c = cfg();
        if (c == null) return;
        switch (s) {
            case 0 -> c.cosWings = i - 1;
            case 1 -> c.cosAura = i - 1;
            case 2 -> c.cosGlint = i == 1;
            case 3 -> c.crewLine = i;
            default -> c.crewBobber = i;
        }
        changed();
    }

    private static List<Slider> sliders(int s) {
        TikiConfig c = cfg();
        List<Slider> out = new ArrayList<>();
        if (c == null) return out;
        if (s == 0) {
            out.add(new Slider("Flap speed", 0.2f, 3f, 0.1f, () -> c.cosWingSpeed, v -> c.cosWingSpeed = v));
            out.add(new Slider("Size", 0.6f, 1.4f, 0.05f, () -> c.cosWingSize, v -> c.cosWingSize = v));
        } else if (s == 1) {
            out.add(new Slider("Amount", 4f, 40f, 1f, () -> (float) c.cosAuraAmount, v -> c.cosAuraAmount = Math.round(v)));
            out.add(new Slider("Speed", 0.2f, 5f, 0.1f, () -> c.cosAuraSpeed, v -> c.cosAuraSpeed = v));
        }
        return out;
    }

    // ------------------------------------------------------------------ layout

    private void layout() {
        int w = Math.min(470, this.width - 20), h = Math.min(270, this.height - 20);
        this.x0 = (this.width - w) / 2;
        this.y0 = (this.height - h) / 2;
        this.x1 = this.x0 + w;
        this.y1 = this.y0 + h;
        this.colL = this.x0 + 96;
        this.colR = this.colL + Math.max(120, (w - 96) * 2 / 5);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor ctx, int mx, int my, float partial) {
        this.layout();
        Theme t = T();
        ctx.fill(0, 0, this.width, this.height, 0x88000000);
        Theme.round(ctx, this.x0, this.y0, this.x1, this.y1, 0xF0000000 | (t.glass & 0xFFFFFF));
        Theme.roundOutline(ctx, this.x0, this.y0, this.x1, this.y1, t.accent);
        ctx.fill(this.colL, this.y0 + 6, this.colL + 1, this.y1 - 6, t.line());
        ctx.fill(this.colR, this.y0 + 6, this.colR + 1, this.y1 - 6, t.line());

        // left: slots
        ctx.text(this.font, Component.literal("§lCosmetics"), this.x0 + 10, this.y0 + 10, t.accent);
        for (int i = 0; i < SLOTS.length; i++) {
            int sy = this.y0 + 28 + i * 22;
            boolean hover = mx >= this.x0 + 6 && mx < this.colL - 6 && my >= sy && my < sy + 18;
            if (i == slot) Theme.round(ctx, this.x0 + 6, sy, this.colL - 6, sy + 18, t.active());
            else if (hover) Theme.round(ctx, this.x0 + 6, sy, this.colL - 6, sy + 18, 0x30FFFFFF);
            boolean on = selected(i) > 0;
            ctx.text(this.font, Component.literal((i == slot ? "§f" : "§7") + SLOTS[i] + (on ? " §a●" : "")), this.x0 + 12, sy + 5, -1);
        }
        ctx.text(this.font, Component.literal("§8Only Light users"), this.x0 + 10, this.y1 - 34, -1);
        ctx.text(this.font, Component.literal("§8see them."), this.x0 + 10, this.y1 - 24, -1);

        // middle: you
        int pcx = (this.colL + this.colR) / 2, pw = Math.min(this.colR - this.colL - 8, 120);
        this.preview(ctx, pcx - pw / 2, this.y0 + 12, pcx + pw / 2, this.y1 - 24);
        String hint = "§8drag to turn";
        ctx.text(this.font, Component.literal(hint), (this.colL + this.colR) / 2 - this.font.width("drag to turn") / 2, this.y1 - 16, -1);

        // right: variants + sliders
        int rx = this.colR + 10, ry = this.y0 + 10, rw = this.x1 - rx - 10;
        ctx.text(this.font, Component.literal("§f§l" + SLOTS[slot]), rx, ry, -1);
        ry += 14;
        this.tiles.clear();
        int perRow = Math.max(1, (rw + GAP) / (TILE + GAP));
        int n = count(slot), sel = selected(slot);
        String hoverName = null;
        for (int i = 0; i < n; i++) {
            int tx = rx + (i % perRow) * (TILE + GAP), ty = ry + (i / perRow) * (TILE + GAP);
            this.tiles.add(new Tile(tx, ty, i));
            boolean hover = mx >= tx && mx < tx + TILE && my >= ty && my < ty + TILE;
            Theme.round(ctx, tx, ty, tx + TILE, ty + TILE, hover ? 0x50FFFFFF : 0x30FFFFFF);
            this.icon(ctx, slot, i, tx, ty);
            if (locked(slot, i)) {
                ctx.fill(tx + 1, ty + 1, tx + TILE - 1, ty + TILE - 1, 0xA0000000);
                ctx.text(this.font, Component.literal("§7✖"), tx + TILE - 9, ty + TILE - 10, -1);
            }
            if (i == sel) Theme.roundOutline(ctx, tx - 1, ty - 1, tx + TILE + 1, ty + TILE + 1, t.accent);
            if (hover) hoverName = name(slot, i) + (locked(slot, i) ? " §8(Light Crew)" : "");
        }
        ry += ((n + perRow - 1) / perRow) * (TILE + GAP) + 2;
        ctx.text(this.font, Component.literal("§7" + (hoverName != null ? hoverName : name(slot, Math.min(sel, n - 1)))), rx, ry, -1);
        ry += 14;
        if (slot >= 3 && !Crew.isLocalCrew()) {
            ctx.text(this.font, Component.literal("§8Lines and bobbers are for"), rx, ry, -1);
            ctx.text(this.font, Component.literal("§8the Light Crew (testers)."), rx, ry + 10, -1);
            ry += 24;
        }
        this.sliderBoxes.clear();
        List<Slider> sl = sliders(slot);
        for (int i = 0; i < sl.size(); i++) {
            Slider s = sl.get(i);
            float v = s.get().get();
            String val = s.step() >= 1f ? String.valueOf(Math.round(v)) : String.format(java.util.Locale.ROOT, "%.1f", v);
            ctx.text(this.font, Component.literal("§7" + s.label() + " §f" + val), rx, ry, -1);
            int by = ry + 11;
            ctx.fill(rx, by + 3, rx + rw, by + 5, 0x50FFFFFF);
            float f = (v - s.min()) / (s.max() - s.min());
            int kx = rx + Math.round(f * (rw - 6));
            ctx.fill(rx, by + 3, kx + 3, by + 5, t.accent);
            Theme.round(ctx, kx, by, kx + 6, by + 8, 0xFFFFFFFF);
            this.sliderBoxes.add(new int[]{rx, by - 2, rx + rw, by + 10, i});
            ry += 26;
        }

        // bottom right: delete, others, done
        TikiConfig c = cfg();
        this.deleteY = this.y1 - 56;
        boolean armed = System.currentTimeMillis() - this.deleteArmed < 3000;
        boolean hDel = mx >= rx && mx < rx + rw && my >= this.deleteY && my < this.deleteY + 14;
        ctx.text(this.font, Component.literal((armed ? "\u00a7c" : hDel ? "\u00a7f" : "\u00a78") + (armed ? "Click again to delete" : "Delete my look from the server")), rx, this.deleteY + 3, -1);
        this.showOthersY = this.y1 - 40;
        boolean others = c == null || c.cosShowOthers;
        boolean hOthers = mx >= rx && mx < rx + rw && my >= this.showOthersY && my < this.showOthersY + 14;
        ctx.text(this.font, Component.literal((hOthers ? "§f" : "§7") + "Others' cosmetics: " + (others ? "§aOn" : "§cOff")), rx, this.showOthersY + 3, -1);
        int dy = this.y1 - 22;
        boolean hDone = mx >= rx && mx < rx + rw && my >= dy && my < dy + 16;
        Theme.round(ctx, rx, dy, rx + rw, dy + 16, hDone ? t.accent : t.active());
        ctx.centeredText(this.font, Component.literal("Done"), rx + rw / 2, dy + 4, -1);
        super.extractRenderState(ctx, mx, my, partial);
    }

    /** Small picture of a variant. */
    private void icon(GuiGraphicsExtractor ctx, int s, int i, int tx, int ty) {
        Matrix3x2fStack ps = ctx.pose();
        int cx = tx + TILE / 2, cy = ty + TILE / 2;
        if ((s == 0 || s == 1) && i == 0 || s == 2 && i == 0) {
            ctx.centeredText(this.font, Component.literal("§8∅"), cx, cy - 4, -1);
            return;
        }
        switch (s) {
            case 0 -> { // three feathers from the wing texture
                for (int k = 0; k < 3; k++) {
                    ps.pushMatrix();
                    ps.translate(cx - 7 + k * 5, ty + 4);
                    ps.scale(1.2f, 1.8f);
                    ctx.blit(RenderPipelines.GUI_TEXTURED, WINGS_TEX, 0, 0, k * 8f, (i - 1) * 12f, 4, 12, 32, 64);
                    ps.popMatrix();
                }
            }
            case 1 -> {
                Identifier tex = Identifier.withDefaultNamespace("textures/particle/" + AURA_ICON[i - 1] + ".png");
                ps.pushMatrix();
                ps.translate(cx - 8, cy - 8);
                ps.scale(2f, 2f);
                ctx.blit(RenderPipelines.GUI_TEXTURED, tex, 0, 0, 0f, 0f, 8, 8, 8, 8);
                ps.popMatrix();
            }
            case 2 -> {
                long t = System.currentTimeMillis();
                for (int k = 0; k < 4; k++) {
                    int a = (int) (90 + 80 * Math.sin(t / 300.0 + k));
                    ctx.fill(tx + 6 + k * 5, ty + 6, tx + 9 + k * 5, ty + TILE - 6, (a << 24) | 0xA070FF);
                }
            }
            case 3 -> {
                for (int k = 0; k < 20; k++) {
                    float u = k / 19f;
                    int col = i == 0 ? 0xFF1A1A1A : Crew.lineColor(i, 1f - u);
                    int y = ty + 8 + Math.round((float) Math.sin(u * Math.PI) * 12);
                    ctx.fill(tx + 5 + k, y, tx + 6 + k, y + 2, col);
                }
            }
            default -> {
                ps.pushMatrix();
                ps.translate(cx - 9, cy - 9);
                if (i == 0) {
                    ps.scale(2.25f, 2.25f);
                    ctx.blit(RenderPipelines.GUI_TEXTURED, Identifier.withDefaultNamespace("textures/entity/fishing/fishing_hook.png"), 0, 0, 0f, 0f, 8, 8, 8, 8);
                } else {
                    int ts = Crew.bobberSize(i);
                    ps.scale(18f / ts, 18f / ts);
                    ctx.blit(RenderPipelines.GUI_TEXTURED, Crew.bobberTexture(i), 0, 0, 0f, 0f, ts, ts, ts, ts);
                }
                ps.popMatrix();
            }
        }
    }

    /** You, live, like in the inventory - but turnable all the way round. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private void preview(GuiGraphicsExtractor ctx, int px0, int py0, int px1, int py1) {
        LocalPlayer p = this.minecraft == null ? null : this.minecraft.player;
        if (p == null) {
            ctx.centeredText(this.font, Component.literal("§8Join a world to see yourself"), (px0 + px1) / 2, (py0 + py1) / 2, -1);
            return;
        }
        try {
            EntityRenderer r = this.minecraft.getEntityRenderDispatcher().getRenderer(p);
            EntityRenderState st = r.createRenderState(p, 1f);
            st.shadowPieces.clear();
            st.outlineColor = 0;
            st.nameTag = null;      // no name plate over the preview
            st.scoreText = null;
            if (st instanceof LivingEntityRenderState ls) {
                ls.bodyRot = 180f + yaw;
                ls.yRot = 0f;
                ls.xRot = 0f;
                ls.boundingBoxWidth /= ls.scale;
                ls.boundingBoxHeight /= ls.scale;
                ls.scale = 1f;
            }
            Quaternionf cam = new Quaternionf().rotateX((float) Math.toRadians(-8));
            Quaternionf rot = new Quaternionf().rotateZ((float) Math.PI).mul(cam);
            Vector3f tr = new Vector3f(0f, st.boundingBoxHeight / 2f + 0.0625f, 0f);
            float scale = (py1 - py0) * 0.30f;
            ctx.entity(st, scale, tr, rot, cam, px0, py0, px1, py1);
        } catch (Throwable t) {
            ctx.centeredText(this.font, Component.literal("§8Preview not available"), (px0 + px1) / 2, (py0 + py1) / 2, -1);
        }
    }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(MouseButtonEvent e, boolean doubled) {
        double mx = e.x(), my = e.y();
        if (e.button() != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT) return super.mouseClicked(e, doubled);
        for (int i = 0; i < SLOTS.length; i++) {
            int sy = this.y0 + 28 + i * 22;
            if (mx >= this.x0 + 6 && mx < this.colL - 6 && my >= sy && my < sy + 18) {
                slot = i;
                if (i == 0) yaw = 160f;
                return true;
            }
        }
        for (Tile t : this.tiles) {
            if (mx >= t.x() && mx < t.x() + TILE && my >= t.y() && my < t.y() + TILE) {
                if (!locked(slot, t.value())) pick(slot, t.value());
                return true;
            }
        }
        for (int[] b : this.sliderBoxes) {
            if (mx >= b[0] && mx < b[2] && my >= b[1] && my < b[3]) {
                this.draggingSlider = b[4];
                this.slide(mx);
                return true;
            }
        }
        int rx = this.colR + 10, rw = this.x1 - rx - 10;
        if (mx >= rx && mx < rx + rw && my >= this.showOthersY && my < this.showOthersY + 14 && cfg() != null) {
            cfg().cosShowOthers = !cfg().cosShowOthers;
            cfg().save();
            return true;
        }
        if (mx >= rx && mx < rx + rw && my >= this.deleteY && my < this.deleteY + 14) {
            if (System.currentTimeMillis() - this.deleteArmed < 3000) {
                this.deleteArmed = 0;
                CrewLive.deleteMine();
            } else {
                this.deleteArmed = System.currentTimeMillis();
            }
            return true;
        }
        int dy = this.y1 - 22;
        if (mx >= rx && mx < rx + rw && my >= dy && my < dy + 16) {
            this.onClose();
            return true;
        }
        if (mx >= this.colL && mx < this.colR && my >= this.y0 && my < this.y1) {
            this.turning = true;
            this.lastX = mx;
            return true;
        }
        return super.mouseClicked(e, doubled);
    }

    private void slide(double mx) {
        if (this.draggingSlider < 0) return;
        List<Slider> sl = sliders(slot);
        if (this.draggingSlider >= sl.size()) return;
        Slider s = sl.get(this.draggingSlider);
        int rx = this.colR + 10, rw = this.x1 - rx - 10;
        float f = (float) Math.max(0, Math.min(1, (mx - rx) / (double) rw));
        float v = s.min() + f * (s.max() - s.min());
        v = Math.round(v / s.step()) * s.step();
        s.set().accept(Math.max(s.min(), Math.min(s.max(), v)));
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent e, double dx, double dy) {
        if (this.draggingSlider >= 0) {
            this.slide(e.x());
            return true;
        }
        if (this.turning) {
            yaw += (float) (e.x() - this.lastX) * 1.6f;
            this.lastX = e.x();
            return true;
        }
        return super.mouseDragged(e, dx, dy);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent e) {
        if (this.draggingSlider >= 0) {
            this.draggingSlider = -1;
            changed();
            return true;
        }
        this.turning = false;
        return super.mouseReleased(e);
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        return super.keyPressed(e);
    }

    @Override
    public void onClose() {
        if (this.minecraft != null) this.minecraft.gui.setScreen(this.parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
