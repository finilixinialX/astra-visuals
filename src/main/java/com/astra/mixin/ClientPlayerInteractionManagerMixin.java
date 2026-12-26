package com.astra.mixin;

import com.astra.module.impl.Criticals;
import net.minecraft.client.network.ClientPlayerInteractionManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayerInteractionManager.class)
public class ClientPlayerInteractionManagerMixin {
    @Inject(method = "attackEntity", at = @At("HEAD"))
    private void astra$critUp(PlayerEntity player, Entity target, CallbackInfo ci) {
        if (Criticals.ready(player)) Criticals.up(player);
    }

    @Inject(method = "attackEntity", at = @At("RETURN"))
    private void astra$critDown(PlayerEntity player, Entity target, CallbackInfo ci) {
        if (Criticals.ready(player)) Criticals.down(player);
    }
}