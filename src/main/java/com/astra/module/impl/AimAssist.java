package com.astra.module.impl;

import com.astra.Astra;
import com.astra.module.Category;
import com.astra.module.Module;
import com.astra.module.Rotation;
import com.astra.module.Setting;
import com.astra.module.TargetUtil;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;

public class AimAssist extends Module {
    public final Setting range = num("range", 4.2f, 1f, 8f);
    public final Setting fov = num("fov", 60f, 5f, 180f);
    public final Setting speed = num("speed", 0.35f, 0.05f, 1f);

    public AimAssist() {
        super("Aim Assist", Category.COMBAT);
    }

    @Override
    public void tick() {
        var p = Astra.mc().player;
        if (p == null) return;

        LivingEntity t = TargetUtil.best(p, range.value, fov.value);
        if (t == null) return;

        float[] r = Rotation.lookAt(p.getEyePos(), t.getLerpedPos(1f).add(0, t.getHeight() * 0.55, 0));
        float k = speed.value;
        p.setYaw(p.getYaw() + Rotation.wrap(r[0] - p.getYaw()) * k);
        p.setPitch(MathHelper.clamp(p.getPitch() + (r[1] - p.getPitch()) * k, -89.5f, 89.5f));
    }
}