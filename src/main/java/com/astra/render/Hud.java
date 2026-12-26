package com.astra.render;

import com.astra.Astra;
import com.astra.module.Module;
import com.astra.module.Modules;
import com.astra.module.TargetUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.RenderTickCounter;
import net.minecraft.entity.LivingEntity;

import java.util.Comparator;
import java.util.List;

public final class Hud {
    private static final int TXT = 0xFFE6E9F2;
    private static final int ACCENT = 0xFF7C5CFF;
    private static final int CYAN = 0xFF22D3EE;
    private static final int WARN = 0xFFF59E0B;

    public static void render(DrawContext ctx, RenderTickCounter counter) {
        MinecraftClient mc = Astra.mc();
        if (mc.player == null || mc.world == null) return;

        TextRenderer tr = mc.textRenderer;
        int sw = mc.getWindow().getScaledWidth();
        int sh = mc.getWindow().getScaledHeight();

        String wm = Astra.NAME + " " + Astra.VERSION;
        ctx.fill(4, 4, 14 + tr.getWidth(wm), 18, 0xC012141A);
        ctx.drawText(tr, wm, 9, 7, ACCENT, true);

        if (Modules.fpsMeter.enabled) {
            String fps = "FPS " + mc.getCurrentFps();
            ctx.fill(sw - tr.getWidth(fps) - 12, 4, sw - 4, 18, 0xC012141A);
            ctx.drawText(tr, fps, sw - tr.getWidth(fps) - 8, 7,
                    mc.getCurrentFps() > 90 ? CYAN : WARN, true);
        }

        if (Modules.arrayList.enabled) {
            List<Module> on = Modules.ALL.stream()
                    .filter(m -> m.enabled)
                    .sorted(Comparator.comparingInt(m -> -tr.getWidth(m.name)))
                    .toList();
            int y = 22;
            int right = sw - 4;
            for (Module m : on) {
                int w = tr.getWidth(m.name);
                ctx.fill(right - w - 6, y, right, y + 10, 0xC012141A);
                ctx.fill(right - 3, y, right, y + 10, ACCENT);
                ctx.drawText(tr, m.name, right - w - 3, y + 1, TXT, false);
                y += 11;
            }
        }

        LivingEntity target = TargetUtil.best(mc.player, 6f, 20f);
        if (target != null) {
            int x = sw / 2 - 45;
            int y = sh / 2 + 40;
            ctx.fill(x, y, x + 90, y + 22, 0xC012141A);
            ctx.fill(x, y, x + 90, y + 1, CYAN);
            ctx.drawText(tr, target.getName().getString(), x + 5, y + 4, TXT, false);
            float hp = Math.max(0f, target.getHealth() / target.getMaxHealth());
            ctx.fill(x + 5, y + 15, x + 85, y + 18, 0xFF2E3444);
            ctx.fill(x + 5, y + 15, x + 5 + (int) (80 * hp), y + 18, ACCENT);
        }
    }
}