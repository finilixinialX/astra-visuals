package com.astra.module;

import java.util.ArrayList;
import java.util.List;

public abstract class Module {
    public final String name;
    public final Category category;
    public boolean enabled;
    public final List<Setting> settings = new ArrayList<>();

    protected Module(String name, Category category) {
        this.name = name;
        this.category = category;
    }

    protected Setting num(String n, float def, float min, float max) {
        Setting s = new Setting(n, def, min, max);
        settings.add(s);
        return s;
    }

    protected Setting opt(String n, boolean def) {
        Setting s = new Setting(n, def);
        settings.add(s);
        return s;
    }

    public void toggle() {
        enabled = !enabled;
        onToggle();
    }

    public void onToggle() { }

    public void onLoad() { }

    public void tick() { }
}