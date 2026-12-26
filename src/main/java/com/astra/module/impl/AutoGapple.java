package com.astra.module.impl;

import com.astra.Astra;
import com.astra.module.Category;
import com.astra.module.Module;
import com.astra.module.Setting;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;

public class AutoGapple extends Module {
    public final Setting hp = num("hp", 16f, 2f, 20f);
    private int delay;

    public AutoGapple() {
        super("Auto Gapple", Category.PLAYER);
    }

    @Override
    public void tick() {
        ClientPlayerEntity p = Astra.mc().player;
        if (p == null) return;
        if (delay > 0) {
            delay--;
            return;
        }
        if (p.getHealth() > hp.value) return;

        if (isApple(p.getOffHandStack())) {
            use(p, Hand.OFF_HAND, -1);
            return;
        }
        var inv = p.getInventory();
        for (int i = 0; i < 9; i++) {
            if (isApple(inv.getStack(i))) {
                use(p, Hand.MAIN_HAND, i);
                return;
            }
        }
    }

    private boolean isApple(ItemStack s) {
        return s.isOf(Items.GOLDEN_APPLE) || s.isOf(Items.ENCHANTED_GOLDEN_APPLE);
    }

    private void use(ClientPlayerEntity p, Hand hand, int slot) {
        var im = Astra.mc().interactionManager;
        if (im == null) return;
        int prev = p.getInventory().selectedSlot;
        if (slot >= 0) p.getInventory().selectedSlot = slot;
        im.interactItem(p, hand);
        if (slot >= 0) p.getInventory().selectedSlot = prev;
        delay = 32;
    }
}