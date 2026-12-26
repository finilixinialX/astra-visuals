package com.astra.module.impl;

import com.astra.Astra;
import com.astra.module.Category;
import com.astra.module.Module;
import com.astra.module.Setting;
import com.astra.module.TargetUtil;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.BowItem;
import net.minecraft.item.CrossbowItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public class BowAim extends Module {
    public final Setting range = num("range", 48f, 8f, 120f);
    public final Setting cone = num("cone", 30f, 5f, 90f);
    public final Setting drag = num("dragFix", 1.015f, 1.0f, 1.06f);

    public BowAim() {
        super("Bow Aim", Category.COMBAT);
    }

    @Override
    public void tick() {
        var p = Astra.mc().player;
        if (p == null || !p.isUsingItem()) return;

        ItemStack st = p.getActiveItem();
        boolean bow = st.getItem() instanceof BowItem;
        boolean cross = st.getItem() instanceof CrossbowItem && CrossbowItem.isCharged(st);
        if (!bow && !cross) return;

        double v = cross ? 3.15 : 3.0 * BowItem.getPullProgress(p.getItemUseTime());
        if (v < 0.5) return;

        LivingEntity t = TargetUtil.best(p, range.value, cone.value);
        if (t == null) return;

        Vec3d from = new Vec3d(p.getX(), p.getEyeY() - 0.1, p.getZ());
        Vec3d to = t.getLerpedPos(1f).add(0, t.getHeight() * 0.5, 0);
        double dx = to.x - from.x;
        double dz = to.z - from.z;
        double flat = Math.hypot(dx, dz);
        double dy = to.y - from.y;
        double g = 0.05;
        if (flat < 0.001) return;

        double disc = v * v * v * v - g * (g * flat * flat + 2.0 * dy * v * v);
        if (disc < 0) return;

        double pitch = Math.toDegrees(Math.atan((v * v - Math.sqrt(disc)) / (g * flat))) * drag.value;
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);

        p.setYaw(yaw);
        p.setPitch((float) MathHelper.clamp(pitch, -89.5, 89.5));
    }
}