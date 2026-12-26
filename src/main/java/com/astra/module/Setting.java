package com.astra.module;

public class Setting {
    public final String name;
    public final boolean isNumber;
    public float value;
    public float min;
    public float max;
    public boolean bool;

    public Setting(String name, float def, float min, float max) {
        this.name = name;
        this.isNumber = true;
        this.value = def;
        this.min = min;
        this.max = max;
    }

    public Setting(String name, boolean def) {
        this.name = name;
        this.isNumber = false;
        this.bool = def;
    }
}