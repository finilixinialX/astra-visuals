package com.astra.module;

import com.astra.Astra;
import com.astra.module.impl.AimAssist;
import com.astra.module.impl.AutoGapple;
import com.astra.module.impl.AutoPotion;
import com.astra.module.impl.BowAim;
import com.astra.module.impl.Criticals;
import com.astra.module.impl.Esp;
import com.astra.module.impl.Tracers;
import com.astra.module.impl.XRay;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.CloudRenderMode;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

public final class Modules {
    public static final List<Module> ALL = new ArrayList<>();

    public static XRay xray;
    public static Esp esp;
    public static Tracers tracers;
    public static AimAssist aimAssist;
    public static BowAim bowAim;
    public static Criticals criticals;
    public static AutoGapple autoGapple;
    public static AutoPotion autoPotion;
    public static Module arrayList;
    public static Module fpsMeter;
    public static Module noParticles;
    public static Module fullbright;
    public static Module noBob;
    public static Module fastClouds;

    public static void init() {
        add(xray = new XRay());
        add(esp = new Esp());
        add(tracers = new Tracers());
        add(aimAssist = new AimAssist());
        add(bowAim = new BowAim());
        add(criticals = new Criticals());
        add(autoGapple = new AutoGapple());
        add(autoPotion = new AutoPotion());

        add(fpsMeter = new SimpleModule("FPS Meter", Category.PERF));
        add(arrayList = new SimpleModule("ArrayList", Category.PERF));

        add(noParticles = new SimpleModule("No Particles", Category.PERF) {
            @Override
            protected void apply() {
                setParticles(enabled ? "MINIMAL" : "ALL");
            }
        });

        add(fullbright = new SimpleModule("Fullbright", Category.PERF) {
            @Override
            protected void apply() {
                var mc = Astra.mc();
                if (mc.options == null) return;
                mc.options.getGamma().setValue(enabled ? 1.0 : 0.5);
            }
        });

        add(noBob = new SimpleModule("No Bob", Category.PERF) {
            @Override
            protected void apply() {
                var mc = Astra.mc();
                if (mc.options == null) return;
                mc.options.getBobView().setValue(!enabled);
            }
        });

        add(fastClouds = new SimpleModule("Fast Clouds", Category.PERF) {
            @Override
            protected void apply() {
                var mc = Astra.mc();
                if (mc.options == null) return;
                mc.options.getCloudRenderMode().setValue(enabled ? CloudRenderMode.OFF : CloudRenderMode.FANCY);
            }
        });
    }

    private static void add(Module m) {
        ALL.add(m);
    }

    /**
     * Ставит режим частиц по имени константы (MINIMAL / ALL).
     * Без прямой ссылки на enum: имя класса в Yarn менялось (ParticleStatus / ParticlesMode),
     * поэтому ищем его рефлексией — собирается при любой версии маппингов.
     */
    private static void setParticles(String constantName) {
        MinecraftClient mc = Astra.mc();
        if (mc.options == null) return;
        try {
            Object opt = mc.options.getClass().getMethod("getParticles").invoke(mc.options);
            Object current = opt.getClass().getMethod("getValue").invoke(opt);
            if (!(current instanceof Enum<?> e)) return;

            for (Object c : e.getDeclaringClass().getEnumConstants()) {
                if (((Enum<?>) c).name().equals(constantName)) {
                    Method setter = opt.getClass().getMethod("setValue", Object.class);
                    setter.invoke(opt, c);
                    return;
                }
            }
        } catch (Exception ignored) {
            // если в этой версии API другой — модуль просто ничего не меняет, сборка остаётся целой
        }
    }

    public static List<Module> byCategory(Category c) {
        return ALL.stream().filter(m -> m.category == c).toList();
    }

    public static List<Module> forPanel(boolean visual) {
        return ALL.stream().filter(m -> m.category.visual == visual).toList();
    }

    public static void tickAll() {
        for (Module m : ALL) if (m.enabled) m.tick();
    }

    public static void disableCheat() {
        for (Module m : new ArrayList<>(forPanel(false))) {
            if (m.enabled) m.toggle();
        }
    }
}