package com.astra.module;

import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;

import java.util.List;

public final class TargetUtil {
    public static LivingEntity best(ClientPlayerEntity p, float range, float fov) {
        if (p == null || p.getWorld() == null) return null;

        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        Vec3d eyes = p.getEyePos();
        Vec3d look = p.getRotationVec(1f);

        Box area = p.getBoundingBox().expand(range + 2.0);
        List<Entity> ents = p.getWorld().getOtherEntities(p, area);

        for (Entity e : ents) {
            if (!(e instanceof LivingEntity)) continue;
            LivingEntity le = (LivingEntity) e;
            if (!le.isAlive() || le instanceof ArmorStandEntity) continue;

            double dist = p.distanceTo(le);
            if (dist > range) continue;

            Vec3d point = le.getLerpedPos(1f).add(0, le.getHeight() * 0.55, 0);
            Vec3d dir = point.subtract(eyes).normalize();
            double angle = Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, dir.dotProduct(look)))));
            if (angle > fov) continue;

            double score = angle * 0.6 + dist * 3.0;
            if (score < bestScore) {
                bestScore = score;
                best = le;
            }
        }
        return best;
    }
}