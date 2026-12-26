package com.astra.module.impl;

import com.astra.Astra;
import com.astra.module.Category;
import com.astra.module.Module;
import com.astra.module.Setting;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;

public class AutoPotion extends Module {
    public final Setting hp = num("hp", 10f, 2f, 20f);
    public final Setting onlySplash = opt("splashOnly", true);
    private int delay;

    public AutoPotion() {
        super("Auto Potion", Category.PLAYER);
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

        var inv = p.getInventory();
        for (int i = 0; i < 9; i++) {
            ItemStack s = inv.getStack(i);
            if (s.isOf(Items.SPLASH_POTION) && good(s)) {
                throwIt(p, i);
                return;
            }
            if (!onlySplash.bool && s.isOf(Items.POTION) && good(s)) {
                throwIt(p, i);
                return;
            }
        }
    }

    private boolean good(ItemStack s) {
        var pc = s.get(DataComponentTypes.POTION_CONTENTS);
        if (pc == null) return false;
        for (StatusEffectInstance inst : pc.getEffects()) {
            var eff = inst.getEffectType();
            if (eff == StatusEffects.INSTANT_HEALTH || eff == StatusEffects.REGENERATION
                    || eff == StatusEffects.STRENGTH || eff == StatusEffects.SPEED) {
                return true;
            }
        }
        return false;
    }

    private void throwIt(ClientPlayerEntity p, int slot) {
        var im = Astra.mc().interactionManager;
        if (im == null) return;
        int prev = p.getInventory().selectedSlot;
        p.getInventory().selectedSlot = slot;
        p.setPitch(85f);
        im.interactItem(p, Hand.MAIN_HAND);
        p.getInventory().selectedSlot = prev;
        delay = 45;
    }
}