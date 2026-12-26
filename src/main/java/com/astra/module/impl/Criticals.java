package com.astra.module.impl;

import com.astra.Astra;
import com.astra.module.Category;
import com.astra.module.Module;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;

public class Criticals extends Module {
    public static Criticals INSTANCE;

    public Criticals() {
        super("Criticals", Category.COMBAT);
        INSTANCE = this;
    }

    public static boolean ready(PlayerEntity p) {
        return INSTANCE != null && INSTANCE.enabled
                && p.isOnGround() && !p.isTouchingWater() && !p.isClimbing()
                && p.getVehicle() == null;
    }

    public static void up(PlayerEntity p) {
        var nh = Astra.mc().getNetworkHandler();
        if (nh == null) return;
        nh.sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(
        p.getX(), p.getY() + 0.0625, p.getZ(), false, false));
    }

    public static void down(PlayerEntity p) {
        var nh = Astra.mc().getNetworkHandler();
        if (nh == null) return;
        nh.sendPacket(new PlayerMoveC2SPacket.PositionAndOnGround(
        p.getX(), p.getY(), p.getZ(), true, false));
    }
}