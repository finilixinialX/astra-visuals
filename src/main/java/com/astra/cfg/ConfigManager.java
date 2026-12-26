package com.astra.cfg;

import com.astra.cheat.CheatState;
import com.astra.module.Module;
import com.astra.module.Modules;
import com.astra.module.Setting;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.stream.Stream;

public final class ConfigManager {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path GAME = FabricLoader.getInstance().getGameDir();

    public static final Path VISUAL_DIR = GAME.resolve("config").resolve("astra-visual");
    public static final Path CHEAT_DIR = GAME.resolve("config").resolve("astra-cheat");

    private static Path visualFile() { return VISUAL_DIR.resolve("visual.json"); }
    private static Path cheatFile() { return CHEAT_DIR.resolve("cheat.json"); }

    public static void ensureDirs() {
        try {
            Files.createDirectories(VISUAL_DIR);
            Files.createDirectories(CHEAT_DIR);
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static void loadAll() {
        ensureDirs();
        load(visualFile(), true);
        load(cheatFile(), false);
        if (!Files.exists(visualFile())) save(visualFile(), true);
        if (!Files.exists(cheatFile())) save(cheatFile(), false);
    }

    private static void load(Path file, boolean visual) {
        if (!Files.exists(file)) return;
        try {
            JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            for (Module m : Modules.forPanel(visual)) {
                JsonObject mo = root.has(m.name) ? root.getAsJsonObject(m.name) : null;
                if (mo == null) continue;
                m.enabled = mo.has("enabled") && mo.get("enabled").getAsBoolean();
                JsonObject so = mo.has("settings") ? mo.getAsJsonObject("settings") : null;
                if (so != null) {
                    for (Setting s : m.settings) {
                        if (!so.has(s.name)) continue;
                        if (s.isNumber) s.value = so.get(s.name).getAsFloat();
                        else s.bool = so.get(s.name).getAsBoolean();
                    }
                }
                m.onLoad();
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void saveAll() {
        save(visualFile(), true);
        save(cheatFile(), false);
    }

    private static void save(Path file, boolean visual) {
        if (!visual && CheatState.ejected()) return;
        try {
            Files.createDirectories(file.getParent());
            JsonObject root = new JsonObject();
            for (Module m : Modules.forPanel(visual)) {
                JsonObject mo = new JsonObject();
                mo.addProperty("enabled", m.enabled);
                JsonObject so = new JsonObject();
                for (Setting s : m.settings) {
                    if (s.isNumber) so.addProperty(s.name, s.value);
                    else so.addProperty(s.name, s.bool);
                }
                mo.add("settings", so);
                root.add(m.name, mo);
            }
            Files.writeString(file, GSON.toJson(root));
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    public static void wipeCheat() {
        if (!Files.exists(CHEAT_DIR)) return;
        try (Stream<Path> st = Files.walk(CHEAT_DIR)) {
            st.sorted(Comparator.reverseOrder()).forEach(p -> {
                try { Files.delete(p); } catch (IOException ignored) { }
            });
        } catch (IOException e) {
            e.printStackTrace();
        }
    }
}