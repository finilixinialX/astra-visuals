package com.astra;

import com.astra.cfg.ConfigManager;
import com.astra.gui.KeyHandler;
import com.astra.module.Modules;
import com.astra.render.Hud;
import com.astra.render.WorldEsp;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;

public class Astra implements ClientModInitializer {
    public static final String NAME = "Astra Visuals";
    public static final String VERSION = "1.21.4";

    @Override
    public void onInitializeClient() {
        Modules.init();
        ConfigManager.loadAll();
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            KeyHandler.tick(client);
            if (client.player != null && client.world != null) Modules.tickAll();
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(c -> ConfigManager.saveAll());
        HudRenderCallback.EVENT.register(Hud::render);
        WorldRenderEvents.AFTER_TRANSLUCENT.register(WorldEsp::render);
    }

    public static MinecraftClient mc() {
        return MinecraftClient.getInstance();
    }
}