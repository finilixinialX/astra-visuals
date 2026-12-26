package com.astra.module.impl;

import com.astra.module.Category;
import com.astra.module.Module;
import com.astra.module.Setting;

public class Tracers extends Module {
    public static Tracers INSTANCE;
    public final Setting range = num("range", 96f, 8f, 300f);
    public final Setting origin = opt("fromCenter", false);

    public Tracers() {
        super("Tracers", Category.RENDER);
        INSTANCE = this;
    }
}