package com.astra.gui;

import com.astra.cfg.ConfigManager;
import com.astra.cheat.CheatState;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public class AstraScreen extends Screen {
    public boolean cheatVisible;

    private final ColumnPanel visual = new ColumnPanel("VISUAL", true);
    private final ColumnPanel cheat = new ColumnPanel("CHEAT", false);

    public AstraScreen() {
        super(Text.literal("Astra"));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return true;
    }

    public void closeAll() {
        cheatVisible = false;
        close();
    }

    @Override
    public void removed() {
        cheatVisible = false;
        visual.dragging = null;
        cheat.dragging = null;
        ConfigManager.saveAll();
        super.removed();
    }

    @Override
    public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
        if (CheatState.ejected()) cheatVisible = false;

        ctx.fill(0, 0, width, height, 0x66101016);
        visual.render(ctx, textRenderer, mouseX, mouseY, width, height, false);

        if (cheatVisible) {
            ctx.fill(0, 0, width, height, 0x4D000000);
            cheat.render(ctx, textRenderer, mouseX, mouseY, width, height, true);
        }

        String hint = "RSHIFT - visual | TAB+RSHIFT - cheat | F10 - panic"
                + (CheatState.ejected() ? " | CHEAT EJECTED" : "");
        ctx.drawText(textRenderer, hint, 8, height - 12, 0xFF8A90A6, false);
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (cheatVisible && cheat.mouseClicked(mouseX, mouseY, button)) return true;
        if (visual.mouseClicked(mouseX, mouseY, button)) return true;
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dx, double dy) {
        if (cheat.mouseDragged(mouseX, mouseY, button, dx, dy)) return true;
        if (visual.mouseDragged(mouseX, mouseY, button, dx, dy)) return true;
        return super.mouseDragged(mouseX, mouseY, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        cheat.mouseReleased(mouseX, mouseY, button);
        visual.mouseReleased(mouseX, mouseY, button);
        return super.mouseReleased(mouseX, mouseY, button);
    }
}