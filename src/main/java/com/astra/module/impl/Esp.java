package com.astra.module.impl;

import com.astra.module.Category;
import com.astra.module.Module;
import com.astra.module.Setting;

public class Esp extends Module {
    public static Esp INSTANCE;
    public final Setting range = num("range", 64f, 8f, 200f);
    public final Setting names = opt("names", true);
    public final Setting health = opt("health", true);

    public Esp() {
        super("ESP (WH)", Category.RENDER);
        INSTANCE = this;
    }
}