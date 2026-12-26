package com.astra.gui;

import com.astra.cfg.ConfigManager;
import com.astra.cheat.CheatState;
import com.astra.module.Category;
import com.astra.module.Module;
import com.astra.module.Modules;
import com.astra.module.Setting;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.util.math.MathHelper;

import java.util.ArrayList;
import java.util.List;

public class ColumnPanel {
    public static final int BG = 0xF212141A;
    public static final int HEADER = 0xF21B1F2A;
    public static final int BORDER = 0xFF2E3444;
    public static final int TXT = 0xFFE6E9F2;
    public static final int DIM = 0xFF8A90A6;
    public static final int ACCENT = 0xFF7C5CFF;
    public static final int CYAN = 0xFF22D3EE;
    public static final int OFF = 0xFF3A4155;

    public static final int COL_W = 148;
    public static final int GAP = 10;
    public static final int ROW_H = 15;
    public static final int HEADER_H = 18;

    public final String title;
    public final boolean visual;
    public Setting dragging;

    private int ox, oy, totalW, totalH, dragX, dragW;
    private final List<Btn> buttons = new ArrayList<>();

    public ColumnPanel(String title, boolean visual) {
        this.title = title;
        this.visual = visual;
    }

    private static final class Btn {
        final String label;
        final int x, y, w, h, color;
        final Runnable action;

        Btn(String label, int x, int y, int w, int h, int color, Runnable action) {
            this.label = label;
            this.x = x;
            this.y = y;
            this.w = w;
            this.h = h;
            this.color = color;
            this.action = action;
        }
    }

    private List<Category> cats() {
        if (visual) return List.of(Category.RENDER, Category.PERF);
        return List.of(Category.COMBAT, Category.PLAYER);
    }

    private int colHeight(Category c) {
        int h = HEADER_H + 8;
        for (Module m : Modules.byCategory(c)) {
            h += ROW_H + (m.enabled ? m.settings.size() * ROW_H : 0) + 2;
        }
        return h;
    }

    public void render(DrawContext ctx, TextRenderer tr, int mx, int my, int sw, int sh, boolean overlay) {
        buttons.clear();
        List<Category> cs = cats();
        int tw = cs.size() * COL_W + (cs.size() - 1) * GAP;
        int maxH = 0;
        for (Category c : cs) maxH = Math.max(maxH, colHeight(c));

        int baseX = (sw - tw) / 2;
        int baseY = overlay ? Math.max(44, (sh - maxH) / 2) : 14;
        this.ox = baseX;
        this.oy = baseY;
        this.totalW = tw;
        this.totalH = maxH;

        if (overlay) {
            int bx = baseX - 8;
            int by = baseY - 30;
            int bh = maxH + 38;
            ctx.fill(bx, by, baseX + tw + 8, by + bh, 0xFA0E1015);
            ctx.drawBorder(bx, by, tw + 16, bh, BORDER);
            ctx.drawText(tr, "Astra " + title, bx + 7, by + 6, ACCENT, true);

            int wipeX = baseX + tw - 4 - 30;
            int ejectX = wipeX - 4 - 38;
            buttons.add(new Btn("EJECT", ejectX, by + 4, 38, 12, ACCENT, CheatState::eject));
            buttons.add(new Btn("WIPE", wipeX, by + 4, 30, 12, 0xFFB93B3B, ConfigManager::wipeCheat));

            for (Btn b : buttons) {
                boolean hov = in(mx, my, b.x, b.y, b.w, b.h);
                ctx.fill(b.x, b.y, b.x + b.w, b.y + b.h, hov ? b.color : 0xFF2E3444);
                ctx.drawText(tr, b.label, b.x + (b.w - tr.getWidth(b.label)) / 2, b.y + 2, TXT, false);
            }
        }

        int colX = baseX;
        for (Category c : cs) {
            drawColumn(ctx, tr, c, colX, baseY, mx, my);
            colX += COL_W + GAP;
        }
    }

    private void drawColumn(DrawContext ctx, TextRenderer tr, Category c, int cx, int cy, int mx, int my) {
        int h = colHeight(c);
        ctx.fill(cx, cy, cx + COL_W, cy + h, BG);
        ctx.drawBorder(cx, cy, COL_W, h, BORDER);
        ctx.fill(cx + 1, cy + 1, cx + COL_W - 1, cy + HEADER_H, HEADER);
        ctx.drawText(tr, c.label, cx + 8, cy + 5, ACCENT, true);

        int ry = cy + HEADER_H + 2;
        for (Module m : Modules.byCategory(c)) {
            if (in(mx, my, cx + 2, ry, COL_W - 4, ROW_H)) {
                ctx.fill(cx + 2, ry, cx + COL_W - 2, ry + ROW_H, 0x552A2F3D);
            }
            ctx.fill(cx + 6, ry + 4, cx + 11, ry + 10, m.enabled ? ACCENT : OFF);
            ctx.drawText(tr, m.name, cx + 16, ry + 3, m.enabled ? TXT : DIM, false);
            ry += ROW_H;

            if (m.enabled) {
                for (Setting s : m.settings) {
                    if (s.isNumber) {
                        int bx = cx + 10;
                        int bw = COL_W - 26;
                        int by = ry + 10;
                        ctx.fill(bx, by, bx + bw, by + 3, BORDER);
                        int f = (int) ((s.value - s.min) / (s.max - s.min) * bw);
                        ctx.fill(bx, by, bx + f, by + 3, ACCENT);
                        ctx.fill(bx + f - 1, by - 2, bx + f + 1, by + 5, CYAN);
                        ctx.drawText(tr, s.name, cx + 10, ry, DIM, false);
                        String v = String.format("%.2f", s.value);
                        ctx.drawText(tr, v, cx + COL_W - 8 - tr.getWidth(v), ry, TXT, false);
                    } else {
                        ctx.drawText(tr, s.name, cx + 10, ry + 3, DIM, false);
                        ctx.fill(cx + COL_W - 20, ry + 4, cx + COL_W - 9, ry + 10, s.bool ? ACCENT : OFF);
                    }
                    ry += ROW_H;
                }
            }
            ry += 2;
        }
    }

    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return false;

        for (Btn b : buttons) {
            if (in(mx, my, b.x, b.y, b.w, b.h)) {
                b.action.run();
                return true;
            }
        }
        if (!in(mx, my, ox - 10, oy - 34, totalW + 20, totalH + 44)) return false;

        int colX = ox;
        for (Category c : cats()) {
            int ry = oy + HEADER_H + 2;
            for (Module m : Modules.byCategory(c)) {
                if (in(mx, my, colX + 2, ry, COL_W - 4, ROW_H)) {
                    m.toggle();
                    return true;
                }
                ry += ROW_H;

                if (m.enabled) {
                    for (Setting s : m.settings) {
                        if (s.isNumber) {
                            int bx = colX + 10;
                            int bw = COL_W - 26;
                            if (in(mx, my, bx - 4, ry, bw + 8, ROW_H)) {
                                dragging = s;
                                dragX = bx;
                                dragW = bw;
                                setSlider(s, mx);
                                return true;
                            }
                        } else if (in(mx, my, colX + COL_W - 24, ry, 18, ROW_H)) {
                            s.bool = !s.bool;
                            return true;
                        }
                        ry += ROW_H;
                    }
                }
                ry += 2;
            }
            colX += COL_W + GAP;
        }
        return false;
    }

    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging == null) return false;
        setSlider(dragging, mx);
        return true;
    }

    public void mouseReleased(double mx, double my, int button) {
        if (button == 0) dragging = null;
    }

    private void setSlider(Setting s, double mx) {
        s.value = s.min + (float) MathHelper.clamp((mx - dragX) / dragW, 0.0, 1.0) * (s.max - s.min);
    }

    private boolean in(double mx, double my, int x, int y, int w, int h) {
        return mx >= x && mx <= x + w && my >= y && my <= y + h;
    }
}