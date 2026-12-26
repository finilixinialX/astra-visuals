package com.astra.gui;

import com.astra.cheat.CheatState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public final class KeyHandler {
    private static boolean prevShift;
    private static boolean prevTab;
    private static boolean prevPanic;

    public static void tick(MinecraftClient mc) {
        long handle = mc.getWindow().getHandle();
        boolean shift = InputUtil.isKeyPressed(handle, GLFW.GLFW_KEY_RIGHT_SHIFT);
        boolean tab = InputUtil.isKeyPressed(handle, GLFW.GLFW_KEY_TAB);
        boolean panic = InputUtil.isKeyPressed(handle, GLFW.GLFW_KEY_F10);

        boolean combo = shift && tab && !(prevShift && prevTab);
        boolean shiftEdge = shift && !prevShift;
        boolean panicEdge = panic && !prevPanic;

        prevShift = shift;
        prevTab = tab;
        prevPanic = panic;

        if (panicEdge) {
            CheatState.eject();
            if (mc.currentScreen instanceof AstraScreen screen) screen.cheatVisible = false;
            return;
        }

        if (combo) {
            if (!(mc.currentScreen instanceof AstraScreen screen)) return;
            if (CheatState.ejected()) return;
            screen.cheatVisible = !screen.cheatVisible;
            return;
        }

        if (shiftEdge && !tab) {
            if (mc.currentScreen == null) {
                mc.setScreen(new AstraScreen());
            } else if (mc.currentScreen instanceof AstraScreen screen) {
                screen.closeAll();
            }
        }
    }
}