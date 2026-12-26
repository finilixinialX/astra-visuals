package com.astra.cheat;

import com.astra.cfg.ConfigManager;
import com.astra.module.Modules;

public final class CheatState {
    private static boolean ejected;

    public static boolean ejected() {
        return ejected;
    }

    public static void eject() {
        if (ejected) return;
        ejected = true;
        Modules.disableCheat();
        ConfigManager.wipeCheat();
    }

    public static void reset() {
        ejected = false;
    }
}