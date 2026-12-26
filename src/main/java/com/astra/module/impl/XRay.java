package com.astra.module.impl;

import com.astra.Astra;
import com.astra.module.Category;
import com.astra.module.Module;
import com.astra.module.Setting;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.BlockTags;

public class XRay extends Module {
    public static XRay INSTANCE;
    public final Setting opacity = num("opacity", 1f, 0.1f, 1f);

    public XRay() {
        super("XRay", Category.RENDER);
        INSTANCE = this;
    }

    @Override
    public void onToggle() {
        reload();
    }

    @Override
    public void onLoad() {
        reload();
    }

    private void reload() {
        var mc = Astra.mc();
        if (mc.world != null && mc.worldRenderer != null) mc.worldRenderer.reload();
    }

    public static boolean active() {
        return INSTANCE != null && INSTANCE.enabled;
    }

    public static boolean isVisible(BlockState s) {
        Block b = s.getBlock();
        if (b == Blocks.ANCIENT_DEBRIS || b == Blocks.NETHER_QUARTZ_ORE
                || b == Blocks.CHEST || b == Blocks.TRAPPED_CHEST
                || b == Blocks.SPAWNER || b == Blocks.BARREL
                || b == Blocks.SHULKER_BOX) {
            return true;
        }
        return s.isIn(BlockTags.COAL_ORES) || s.isIn(BlockTags.IRON_ORES)
                || s.isIn(BlockTags.GOLD_ORES) || s.isIn(BlockTags.DIAMOND_ORES)
                || s.isIn(BlockTags.EMERALD_ORES) || s.isIn(BlockTags.REDSTONE_ORES)
                || s.isIn(BlockTags.LAPIS_ORES) || s.isIn(BlockTags.COPPER_ORES);
    }
}