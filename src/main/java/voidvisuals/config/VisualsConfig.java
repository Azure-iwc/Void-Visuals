package voidvisuals.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.util.math.Vec3d;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Конфиг визуалов. Хранится в .minecraft/config/void-visuals.json
 */
public class VisualsConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static Path configPath() {
        return FabricLoader.getInstance().getConfigDir().resolve("void-visuals.json");
    }

    // ===== ESP по сущностям =====
    public boolean playerEsp = true;      // подсветка игроков сквозь стены
    public boolean mobEsp = false;        // подсветка мобов
    public boolean itemEsp = false;       // подсветка выброшенных предметов
    public boolean espBoxes = true;       // рисовать боксы (Outline)
    public boolean espFilled = false;     // рисовать залитые полупрозрачные боксы
    public boolean espTracers = false;    // линии ("трассеры") от точки прицела к сущностям
    public boolean espNames = true;       // ники над головой
    public boolean espHealth = true;      // полоска HP под ником
    public double maxEntityDistance = 128; // радиус, м

    // ===== Цвета (0xRRGGBB) =====
    public int playerColor = 0xFF5555;
    public int teamColor   = 0x55AAFF; // свои (та же команда/френдли)
    public int mobColor    = 0xFFAA00;
    public int itemColor   = 0xAA55FF;

    // ===== Chest ESP =====
    public boolean chestEsp = true;       // подсветка сундуков/контейнеров сквозь стены
    public boolean highlightOpened = true;// подсвечивать открытые чужие сундуки другим цветом
    public int chestColor = 0xFFDD55;
    public int openedChestColor = 0xFF8800;
    public double chestDistance = 64;

    // ===== Ore ESP =====
    public boolean oreEsp = false;        // подсветка руд сквозь стены
    public int oreDistance = 32;
    /** какие блоки подсвечивать: id -> цвет */
    public java.util.Map<String, Integer> oreColors = defaultOres();

    public static java.util.Map<String, Integer> defaultOres() {
        java.util.Map<String, Integer> m = new java.util.LinkedHashMap<>();
        m.put("minecraft:diamond_ore", 0x4AEDD9);
        m.put("minecraft:deepslate_diamond_ore", 0x4AEDD9);
        m.put("minecraft:emerald_ore", 0x17DD62);
        m.put("minecraft:deepslate_emerald_ore", 0x17DD62);
        m.put("minecraft:gold_ore", 0xFCEE4B);
        m.put("minecraft:deepslate_gold_ore", 0xFCEE4B);
        m.put("minecraft:netherite_block", 0x443A3B);
        return m;
    }

    public void save() {
        try {
            Files.writeString(configPath(), GSON.toJson(this), StandardCharsets.UTF_8);
        } catch (IOException ignored) {
        }
    }

    public static VisualsConfig load() {
        try {
            Path p = configPath();
            if (Files.exists(p)) {
                String json = Files.readString(p, StandardCharsets.UTF_8);
                VisualsConfig c = GSON.fromJson(json, VisualsConfig.class);
                if (c != null) return c;
            }
        } catch (Exception ignored) {
        }
        VisualsConfig c = new VisualsConfig();
        c.save();
        return c;
    }

    /** Проверка, попадает ли позиция в радиус действия визуалов. */
    public boolean inRange(Vec3d playerPos, Vec3d targetPos, double distance) {
        return playerPos.squaredDistanceTo(targetPos) <= distance * distance;
    }
}
