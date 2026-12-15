package com.skymaxx.tiki.light;

import com.skymaxx.tiki.TikiGambleClient;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix3x2fStack;

/**
 * Light Wrapped: five cards about your fishing month or year, like a music app's year in review.
 * Cards are laid out on a fixed 320 x 200 card and scaled to the window. Click, arrow keys or the wheel to
 * move on, the tabs on top switch between this month, last month and the year. The last card can be saved
 * as a screenshot (the hints and buttons hide for that one frame). Everything comes from wrapped.json.
 */
public final class WrappedScreen extends Screen {
    private static final int CW = 320;
    private static final int CH = 200;
    private static final int PAGES = 5;
    private static final long SLIDE_MS = 320L;
    private static final long COUNT_MS = 900L;
    private static final String[] MOBS = {"tiki", "boa", "jawbus", "thunder", "ragnarok", "plhlegblast", "grim", "yeti"};
    private static final String[] NAMES = {"Wiki Tiki", "Titanoboa", "Lord Jawbus", "Thunder", "Ragnarok", "Plhlegblast", "Grim Reaper", "Yeti"};
    private static final String[] ICONS = {"TIKIMASK", "BOAHEAD", "JAWBUSHEAD", "THUNDERHEAD", "RAGHEAD", "PLHLEGHEAD", "GRIMHEAD", "YETIHEAD"};
    private static final int[] COLORS = {0x1D9E75, 0x5DBB3A, 0xFF5A2A, 0x4AA3FF, 0xD0202E, 0x5FD35F, 0x78FFC8, 0xBFE9FF};

    private final Screen parent;
    private final String[] periods = {Wrapped.thisMonth(), Wrapped.lastMonth(), Wrapped.thisYear()};
    private int period;
    private Wrapped.Month m;
    private int page;
    private int from = -1;
    private long pageAt = System.currentTimeMillis();
    private int shotFrames = -1;

    public WrappedScreen(Screen parent) {
        super(Component.literal("Light Wrapped"));
        this.parent = parent;
        Wrapped.save();
        load();
    }

    private void load() {
        m = Wrapped.get(periods[period]);
    }

    private float k() {
        return Math.max(0.5f, Math.min((this.width - 40f) / CW, (this.height - 90f) / CH));
    }

    private static String label(String p) {
        if (p.length() == 4) return p;
        try {
            java.time.YearMonth ym = java.time.YearMonth.parse(p);
            return ym.getMonth().getDisplayName(java.time.format.TextStyle.FULL, Locale.ENGLISH) + " " + ym.getYear();
        } catch (Throwable t) {
            return p;
        }
    }

    private static String n(long v) {
        return String.format(Locale.ROOT, "%,d", v);
    }

    private static int a(float alpha, int rgb) {
        return ((int) (Math.max(0f, Math.min(1f, alpha)) * 255) << 24) | (rgb & 0xFFFFFF);
    }

    private static int dark(int rgb, float f) {
        int r = (int) (((rgb >> 16) & 255) * f), g = (int) (((rgb >> 8) & 255) * f), b = (int) ((rgb & 255) * f);
        return (r << 16) | (g << 8) | b;
    }

    /** 0 → 1 over COUNT_MS after the card came in, eased out. */
    private float count() {
        float t = Math.min(1f, (System.currentTimeMillis() - pageAt - SLIDE_MS * 0.5f) / COUNT_MS);
        if (t <= 0) return 0;
        return 1f - (1f - t) * (1f - t) * (1f - t);
    }

    // ------------------------------------------------------------------ render

    @Override
    public void extractRenderState(GuiGraphicsExtractor ctx, int mouseX, int mouseY, float partial) {
        ctx.fill(0, 0, this.width, this.height, 0xE00A0712);
        boolean shot = shotFrames >= 0;
        if (shot) shotFrames++;
        float k = k();
        float cx = this.width / 2f;
        float cy = this.height / 2f + 6;
        long since = System.currentTimeMillis() - pageAt;
        float slide = Math.min(1f, since / (float) SLIDE_MS);
        float ease = 1f - (1f - slide) * (1f - slide);
        Matrix3x2fStack ps = ctx.pose();
        if (from >= 0 && slide < 1f) {
            int dir = page > from ? 1 : -1;
            ps.pushMatrix();
            ps.translate(cx - dir * ease * 60f * k, cy);
            ps.scale(k, k);
            card(ctx, from, 1f - ease);
            ps.popMatrix();
        }
        ps.pushMatrix();
        int dir = from < 0 ? 1 : (page > from ? 1 : -1);
        ps.translate(cx + dir * (1f - ease) * 60f * k, cy);
        ps.scale(k, k);
        card(ctx, page, ease);
        ps.popMatrix();

        if (!shot) {
            // tabs
            int ty = (int) (cy - CH / 2f * k) - 22;
            int tx = (int) cx - 150;
            for (int i = 0; i < periods.length; i++) {
                String s = i == 0 ? "This month" : i == 1 ? "Last month" : periods[i];
                int w = 96;
                int x = tx + i * 102;
                boolean on = i == period;
                boolean hover = mouseX >= x && mouseX < x + w && mouseY >= ty && mouseY < ty + 16;
                ctx.fill(x, ty, x + w, ty + 16, on ? 0xFF534AB7 : hover ? 0x40FFFFFF : 0x20FFFFFF);
                ctx.centeredText(this.font, Component.literal(s), x + w / 2, ty + 4, on ? 0xFFFFFFFF : 0xFFAFA9EC);
            }
            int by = (int) (cy + CH / 2f * k) + 8;
            if (page == PAGES - 1) {
                button(ctx, "Save image", (int) cx - 104, by, mouseX, mouseY, 0xFFFAC775);
                button(ctx, "Close", (int) cx + 4, by, mouseX, mouseY, 0xFFAFA9EC);
            } else {
                ctx.centeredText(this.font, Component.literal("§7Click, arrow keys or wheel · §8ESC to close"), (int) cx, by + 4, -1);
            }
        }
        super.extractRenderState(ctx, mouseX, mouseY, partial);
    }

    private void button(GuiGraphicsExtractor ctx, String text, int x, int y, int mx, int my, int color) {
        boolean hover = mx >= x && mx < x + 100 && my >= y && my < y + 18;
        ctx.fill(x, y, x + 100, y + 18, color);
        ctx.fill(x + 2, y + 2, x + 98, y + 16, hover ? 0xFF2A2140 : 0xFF17102B);
        ctx.centeredText(this.font, Component.literal(text), x + 50, y + 5, color);
    }

    /** One card, drawn around (0, 0) in card space. */
    private void card(GuiGraphicsExtractor ctx, int which, float alpha) {
        if (alpha <= 0.02f) return;
        int bg, border, accent;
        int top = topMob();
        switch (which) {
            case 1 -> {
                int c = top < 0 ? 0x534AB7 : COLORS[top];
                bg = dark(c, 0.16f);
                border = c;
                accent = c;
            }
            case 2 -> {
                bg = 0x2B1A05;
                border = 0xEF9F27;
                accent = 0xFAC775;
            }
            case 3 -> {
                bg = 0x0E1B2E;
                border = 0x378ADD;
                accent = 0x85B7EB;
            }
            case 4 -> {
                bg = 0x100C1E;
                border = 0xFAC775;
                accent = 0xFAC775;
            }
            default -> {
                bg = 0x17102B;
                border = 0x534AB7;
                accent = 0xAFA9EC;
            }
        }
        int x0 = -CW / 2, y0 = -CH / 2, x1 = CW / 2, y1 = CH / 2;
        ctx.fill(x0, y0, x1, y1, a(alpha, border));
        ctx.fill(x0 + 3, y0 + 3, x1 - 3, y1 - 3, a(alpha, bg));
        // a few pixel "stars" in the corner, like the Light menu
        ctx.fill(x1 - 30, y0 + 22, x1 - 28, y0 + 24, a(alpha * 0.5f, accent));
        ctx.fill(x1 - 18, y0 + 34, x1 - 16, y0 + 36, a(alpha * 0.35f, accent));
        ctx.fill(x1 - 42, y0 + 40, x1 - 41, y0 + 41, a(alpha * 0.4f, accent));
        // progress bar
        int seg = (CW - 28 - 4 * 4) / PAGES;
        for (int i = 0; i < PAGES; i++) {
            int sx = x0 + 14 + i * (seg + 4);
            ctx.fill(sx, y0 + 10, sx + seg, y0 + 12, a(i <= which ? alpha : alpha * 0.2f, 0xFFFFFF));
        }
        int L = x0 + 18;
        float c = which == page ? count() : 1f;
        String when = label(periods[period]).toUpperCase(Locale.ROOT);
        if (m.empty() && which < 4) {
            small(ctx, "LIGHT WRAPPED · " + when, L, y0 + 22, a(alpha, accent));
            big(ctx, "Not much yet", L, y0 + 60, 2.4f, a(alpha, 0xFFFFFF));
            text(ctx, "Go fish - Light fills this as you play.", L, y0 + 92, a(alpha, 0xCECBF6));
            text(ctx, "Try last month or the year up top.", L, y0 + 106, a(alpha, 0x8F88C8));
            footer(ctx, alpha, accent);
            return;
        }
        switch (which) {
            case 0 -> {
                long caught = m.caught() > 0 ? m.caught() : m.killed();
                small(ctx, "LIGHT WRAPPED · " + when, L, y0 + 22, a(alpha, accent));
                big(ctx, n(Math.round(caught * c)), L, y0 + 56, 4f, a(alpha, 0xFFFFFF));
                text(ctx, m.caught() > 0 ? "sea creatures caught" : "gambling mobs killed", L, y0 + 96, a(alpha, 0xEEEDFE));
                long h = m.rodMs / 3_600_000L, min = m.rodMs / 60_000L % 60;
                text(ctx, (h > 0 ? h + " h " : "") + min + " min with a rod in your hand", L, y0 + 116, a(alpha, 0xCECBF6));
                String fav = favCatch();
                if (fav != null) text(ctx, "Caught most: " + fav, L, y0 + 130, a(alpha, 0x8F88C8));
                footer(ctx, alpha, accent);
            }
            case 1 -> {
                small(ctx, "YOUR TOP SEA CREATURE", L, y0 + 22, a(alpha, accent));
                if (top < 0) {
                    big(ctx, "No big one yet", L, y0 + 60, 2.4f, a(alpha, 0xFFFFFF));
                    text(ctx, "Wiki Tiki, Titanoboa and the Lava mobs count here.", L, y0 + 92, a(alpha, 0xCECBF6));
                    footer(ctx, alpha, accent);
                    return;
                }
                big(ctx, NAMES[top].toUpperCase(Locale.ROOT), L, y0 + 50, 2.6f, a(alpha, 0xFFFFFF));
                long kills = m.kills.getOrDefault(MOBS[top], 0L);
                big(ctx, n(Math.round(kills * c)), L, y0 + 84, 2.4f, a(alpha, accent));
                text(ctx, "kills", L + (int) (this.font.width(n(kills)) * 2.4f) + 6, y0 + 92, a(alpha, 0xFFFFFF));
                Bestiary.Rank r = Bestiary.get(NAMES[top]);
                if (r != null) text(ctx, "Bestiary rank #" + n(r.rank), L, y0 + 114, a(alpha, accent));
                ItemStack icon = GambleArt.icon(ICONS[top]);
                if (alpha > 0.5f) {
                    float bob = (float) Math.sin(System.currentTimeMillis() / 400.0) * 2f;
                    GambleArt.item(ctx, this.font, icon, x1 - 62, y0 + 70 + bob, 64, 1f);
                }
                // #2 and #3
                List<Integer> order = ranked();
                int chipX = L;
                for (int i = 1; i < Math.min(3, order.size()); i++) {
                    int mi = order.get(i);
                    String s = "#" + (i + 1) + " " + NAMES[mi].toUpperCase(Locale.ROOT) + " " + n(m.kills.getOrDefault(MOBS[mi], 0L));
                    chipX = chip(ctx, s, chipX, y1 - 28, accent, alpha) + 6;
                }
            }
            case 2 -> {
                small(ctx, "BEST DROP", L, y0 + 22, a(alpha, accent));
                Wrapped.Best b = m.best;
                if (b == null) {
                    big(ctx, "Still hunting", L, y0 + 60, 2.4f, a(alpha, 0xFFFFFF));
                    text(ctx, "No rare drop in this time - next one is yours.", L, y0 + 92, a(alpha, 0xFAEEDA));
                    footer(ctx, alpha, accent);
                    return;
                }
                big(ctx, b.drop.toUpperCase(Locale.ROOT), L, y0 + 50, 2.4f, a(alpha, accent));
                if (b.price > 0) big(ctx, LavaPrices.format(Math.round(b.price * c)) + " coins", L, y0 + 80, 1.6f, a(alpha, 0xFFFFFF));
                String date = new SimpleDateFormat("MMM d", Locale.ENGLISH).format(new Date(b.ms));
                text(ctx, date + " · from " + b.mobName + (b.dry > 1 ? " · after " + n(b.dry) + " kills" : ""), L, y0 + 106, a(alpha, 0xFAEEDA));
                text(ctx, m.drops + (m.drops == 1 ? " rare drop" : " rare drops") + " · " + LavaPrices.format(m.value) + " coins in total", L, y0 + 120, a(alpha, 0xC9A66B));
                if (alpha > 0.5f) {
                    float bob = (float) Math.sin(System.currentTimeMillis() / 400.0) * 2f;
                    GambleArt.item(ctx, this.font, LavaScene.iconForDrop(b.drop), x1 - 58, y0 + 92 + bob, 56, 1f);
                }
            }
            case 3 -> {
                small(ctx, "YOUR LUCK", L, y0 + 22, a(alpha, accent));
                String luck = luck();
                big(ctx, luck == null ? "-" : luck, L, y0 + 56, 4f, a(alpha, 0xFFFFFF));
                text(ctx, luck == null ? "Kill some Wiki Tikis or Titanoboas first." : "Wiki Tiki & Titanoboa luck, all time", L, y0 + 96, a(alpha, 0xB5D4F4));
                int chipX = L;
                if (m.longestDry > 0) chipX = chip(ctx, "LONGEST DRY " + n(m.longestDry), chipX, y1 - 28, accent, alpha) + 6;
                if (m.rng > 0) chipX = chip(ctx, "RNG " + m.rng, chipX, y1 - 28, accent, alpha) + 6;
                chip(ctx, "ACHIEVEMENTS " + achievements(), chipX, y1 - 28, accent, alpha);
            }
            default -> {
                String name = Minecraft.getInstance().getUser().getName();
                small(ctx, name.toUpperCase(Locale.ROOT) + " · " + when, L, y0 + 22, a(alpha, accent));
                small(ctx, "⚡ LIGHT", x1 - 18 - Math.round(this.font.width("⚡ LIGHT") * 0.9f), y0 + 22, a(alpha, 0x7F77DD));
                long caught = m.caught() > 0 ? m.caught() : m.killed();
                stat(ctx, m.caught() > 0 ? "CAUGHT" : "KILLED", n(caught), L, y0 + 46, 0xAFA9EC, alpha);
                stat(ctx, "TOP", top < 0 ? "-" : NAMES[top], L + 146, y0 + 46, top < 0 ? 0xAFA9EC : COLORS[top], alpha);
                stat(ctx, "BEST DROP", m.best == null ? "-" : m.best.drop, L, y0 + 96, 0xFAC775, alpha);
                String luck = luck();
                stat(ctx, "LUCK", luck == null ? "-" : luck, L + 146, y0 + 96, 0x85B7EB, alpha);
                long h = m.rodMs / 3_600_000L;
                text(ctx, n(m.killed()) + " big ones · " + m.drops + " rare drops · " + h + " h fishing", L, y1 - 26, a(alpha, 0x8F88C8));
            }
        }
    }

    private void footer(GuiGraphicsExtractor ctx, float alpha, int accent) {
        small(ctx, "⚡ Light", -CW / 2 + 18, CH / 2 - 20, a(alpha * 0.8f, accent));
        String s = "click ▸";
        small(ctx, s, CW / 2 - 18 - Math.round(this.font.width(s) * 0.9f), CH / 2 - 20, a(alpha * 0.8f, accent));
    }

    private void small(GuiGraphicsExtractor ctx, String s, int x, int y, int color) {
        Matrix3x2fStack ps = ctx.pose();
        ps.pushMatrix();
        ps.translate(x, y);
        ps.scale(0.9f, 0.9f);
        ctx.text(this.font, Component.literal(s).withStyle(ChatFormatting.BOLD), 0, 0, color, false);
        ps.popMatrix();
    }

    private void text(GuiGraphicsExtractor ctx, String s, int x, int y, int color) {
        ctx.text(this.font, Component.literal(s), x, y, color, false);
    }

    /** Big bold text, left aligned, shrunk if it would leave the card. */
    private void big(GuiGraphicsExtractor ctx, String s, int x, int y, float scale, int color) {
        Component c = Component.literal(s).withStyle(ChatFormatting.BOLD);
        float max = (CW - 36f - 70f) / Math.max(1, this.font.width(c));
        float sc = Math.min(scale, Math.max(1f, max));
        Matrix3x2fStack ps = ctx.pose();
        ps.pushMatrix();
        ps.translate(x, y - 4 * sc);
        ps.scale(sc, sc);
        ctx.text(this.font, c, 1, 1, (color & 0xFF000000) | 0x000000, false);
        ctx.text(this.font, c, 0, 0, color, false);
        ps.popMatrix();
    }

    private int chip(GuiGraphicsExtractor ctx, String s, int x, int y, int color, float alpha) {
        int w = Math.round(this.font.width(s) * 0.8f) + 10;
        ctx.fill(x, y, x + w, y + 13, a(alpha, color));
        ctx.fill(x + 1, y + 1, x + w - 1, y + 12, a(alpha, 0x0A0712));
        Matrix3x2fStack ps = ctx.pose();
        ps.pushMatrix();
        ps.translate(x + 5, y + 3.5f);
        ps.scale(0.8f, 0.8f);
        ctx.text(this.font, Component.literal(s), 0, 0, a(alpha, color), false);
        ps.popMatrix();
        return x + w;
    }

    private void stat(GuiGraphicsExtractor ctx, String label, String value, int x, int y, int color, float alpha) {
        small(ctx, label, x, y, a(alpha, color));
        String v = value;
        while (v.length() > 3 && this.font.width(v) * 1.6f > 136) v = v.substring(0, v.length() - 1);
        big(ctx, v, x, y + 22, 1.6f, a(alpha, 0xFFFFFF));
    }

    // ------------------------------------------------------------------ data

    private List<Integer> ranked() {
        List<Integer> out = new ArrayList<>();
        for (int i = 0; i < MOBS.length; i++) if (m.kills.getOrDefault(MOBS[i], 0L) > 0) out.add(i);
        out.sort((x, y) -> Long.compare(m.kills.getOrDefault(MOBS[y], 0L), m.kills.getOrDefault(MOBS[x], 0L)));
        return out;
    }

    private int topMob() {
        List<Integer> r = ranked();
        return r.isEmpty() ? -1 : r.get(0);
    }

    private String favCatch() {
        String best = null;
        long n = 0;
        for (Map.Entry<String, Long> e : m.catches.entrySet()) {
            if (e.getValue() > n) {
                n = e.getValue();
                best = e.getKey();
            }
        }
        return best == null ? null : best + " (" + n(n) + ")";
    }

    private static String luck() {
        try {
            com.skymaxx.tiki.config.TikiStats s = TikiGambleClient.stats;
            if (s == null) return null;
            double v = Luck.overall(s);
            if (Double.isNaN(v)) return null;
            return Luck.format(v);
        } catch (Throwable t) {
            return null;
        }
    }

    private static String achievements() {
        try {
            return Achievements.count(TikiGambleClient.config) + " / " + Achievements.values().length;
        } catch (Throwable t) {
            return "-";
        }
    }

    // ------------------------------------------------------------------ input

    private void go(int to) {
        if (to < 0 || to >= PAGES || to == page) return;
        from = page;
        page = to;
        pageAt = System.currentTimeMillis();
        play(to == PAGES - 1 ? SoundEvents.PLAYER_LEVELUP : SoundEvents.UI_BUTTON_CLICK.value(), to == PAGES - 1 ? 0.6f : 1f, to == PAGES - 1 ? 1.4f : 1.2f);
    }

    private void play(SoundEvent s, float vol, float pitch) {
        if (this.minecraft != null) this.minecraft.getSoundManager().play(SimpleSoundInstance.forUI(s, pitch, vol));
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_RIGHT || event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_SPACE) {
            go(page + 1);
            return true;
        }
        if (event.key() == com.mojang.blaze3d.platform.InputConstants.KEY_LEFT) {
            go(page - 1);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        go(page + (scrollY < 0 ? 1 : -1));
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubled) {
        if (event.button() != com.mojang.blaze3d.platform.InputConstants.MOUSE_BUTTON_LEFT || shotFrames >= 0) return super.mouseClicked(event, doubled);
        double mx = event.x(), my = event.y();
        float k = k();
        float cx = this.width / 2f;
        float cy = this.height / 2f + 6;
        int ty = (int) (cy - CH / 2f * k) - 22;
        if (my >= ty && my < ty + 16) {
            int tx = (int) cx - 150;
            for (int i = 0; i < periods.length; i++) {
                int x = tx + i * 102;
                if (mx >= x && mx < x + 96 && i != period) {
                    period = i;
                    load();
                    from = -1;
                    page = 0;
                    pageAt = System.currentTimeMillis();
                    play(SoundEvents.UI_BUTTON_CLICK.value(), 1f, 1f);
                    return true;
                }
            }
            return true;
        }
        int by = (int) (cy + CH / 2f * k) + 8;
        if (page == PAGES - 1 && my >= by && my < by + 18) {
            if (mx >= cx - 104 && mx < cx - 4) {
                shotFrames = 0;
                return true;
            }
            if (mx >= cx + 4 && mx < cx + 104) {
                onClose();
                return true;
            }
        }
        go(mx < cx - CW / 4f * k ? page - 1 : page + 1);
        return true;
    }

    @Override
    public void tick() {
        // the buttons are hidden now: save what is on screen, then show them again
        if (shotFrames >= 3) {
            shotFrames = -1;
            Minecraft mc = Minecraft.getInstance();
            mc.execute(() -> {
                try {
                    net.minecraft.client.Screenshot.grab(mc, false);
                } catch (Throwable e) {
                    TikiGambleClient.LOGGER.warn("[Light] wrapped screenshot failed", e);
                }
            });
            play(SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, 1f, 1f);
        }
    }

    @Override
    public void onClose() {
        Wrapped.save();
        if (this.minecraft != null) this.minecraft.gui.setScreen(this.parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
