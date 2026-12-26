package com.astra.module;

public class SimpleModule extends Module {
    public SimpleModule(String name, Category category) {
        super(name, category);
    }

    @Override
    public void onToggle() {
        apply();
    }

    @Override
    public void onLoad() {
        apply();
    }

    protected void apply() { }
}