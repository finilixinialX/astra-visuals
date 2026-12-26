package com.astra.mixin;

import com.astra.module.impl.XRay;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractBlock.AbstractBlockState.class)
public class AbstractBlockStateMixin {
    @Inject(method = "getRenderType", at = @At("HEAD"), cancellable = true)
    private void astra$getRenderType(CallbackInfoReturnable<BlockRenderType> cir) {
        if (!XRay.active()) return;
        BlockState self = (BlockState) (Object) this;
        if (!XRay.isVisible(self)) cir.setReturnValue(BlockRenderType.INVISIBLE);
    }
}