package com.astra.mixin;

import com.astra.module.impl.XRay;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.BlockView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Block.class)
public class BlockMixin {
    @Inject(method = "shouldDrawSide", at = @At("RETURN"), cancellable = true)
    private static void astra$shouldDrawSide(BlockState state, BlockView world, BlockPos pos,
                                             Direction side, BlockPos otherPos,
                                             CallbackInfoReturnable<Boolean> cir) {
        if (!XRay.active()) return;
        if (XRay.isVisible(state)) cir.setReturnValue(true);
    }
}