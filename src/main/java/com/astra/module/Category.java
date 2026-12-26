package com.astra.module;

public enum Category {
    RENDER("RENDER", true),
    PERF("PERF", true),
    COMBAT("COMBAT", false),
    PLAYER("PLAYER", false);

    public final String label;
    public final boolean visual;

    Category(String label, boolean visual) {
        this.label = label;
        this.visual = visual;
    }
}