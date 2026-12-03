package dev.leivur.chesttoshulker.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Server-side limits and filters at config/chesttoshulker/config.json. The client can never exceed these. */
public final class ModConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static ModConfig instance = new ModConfig();

    /** Max search radius (blocks) a client may request. */
    public int maxRadius = 12;
    /** Block positions inspected per tick during the scan phase. */
    public int scanBlocksPerTick = 4096;
    /** Max item stacks moved per tick. */
    public int maxStacksPerTick = 64;
    /** Soft time budget per tick for moving items (microseconds). */
    public int maxMicrosPerTick = 1500;
    /** Ticks a player must wait between jobs. */
    public int cooldownTicks = 40;
    /** Also pull items out of placed shulker boxes. */
    public boolean includePlacedShulkers = false;
    /** Entries ("minecraft:diamond" or "#minecraft:logs") that are never moved. */
    public List<String> blacklist = new ArrayList<>();
    /** If not empty, only matching items are moved. Same entry format as the blacklist. */
    public List<String> whitelist = new ArrayList<>();
    /** Categories for BY_CATEGORY mode, first match wins. Unmatched items fall back to food/gear/blocks/misc. */
    public List<Category> categories = defaultCategories();

    public static final class Category {
        public String name;
        public List<String> entries = new ArrayList<>();

        public Category() {}

        public Category(String name, String... entries) {
            this.name = name;
            this.entries = new ArrayList<>(List.of(entries));
        }
    }

    public static List<Category> defaultCategories() {
        return new ArrayList<>(List.of(
                new Category("ores", "#minecraft:ores", "#minecraft:coals", "minecraft:raw_iron",
                        "minecraft:raw_copper", "minecraft:raw_gold", "minecraft:diamond", "minecraft:emerald",
                        "minecraft:lapis_lazuli", "minecraft:redstone", "minecraft:iron_ingot",
                        "minecraft:gold_ingot", "minecraft:copper_ingot", "minecraft:netherite_ingot"),
                new Category("wood", "#minecraft:logs", "#minecraft:planks", "#minecraft:saplings",
                        "#minecraft:leaves", "minecraft:stick"),
                new Category("stone", "minecraft:stone", "minecraft:cobblestone", "minecraft:deepslate",
                        "minecraft:cobbled_deepslate", "minecraft:granite", "minecraft:diorite",
                        "minecraft:andesite", "minecraft:tuff", "#minecraft:stone_bricks"),
                new Category("dirt", "#minecraft:dirt", "#minecraft:sand", "minecraft:gravel", "minecraft:clay_ball",
                        "#minecraft:grass_blocks"),
                new Category("gear", "#minecraft:pickaxes", "#minecraft:axes", "#minecraft:shovels",
                        "#minecraft:hoes", "#minecraft:head_armor", "#minecraft:chest_armor",
                        "#minecraft:leg_armor", "#minecraft:foot_armor", "#minecraft:spears"),
                new Category("food", "#minecraft:meat", "#minecraft:fishes", "minecraft:bread",
                        "minecraft:wheat", "minecraft:carrot", "minecraft:potato"),
                new Category("plants", "#minecraft:flowers", "#minecraft:small_flowers", "#minecraft:mushrooms")));
    }

    public static Path dir() {
        return FabricLoader.getInstance().getConfigDir().resolve("chesttoshulker");
    }

    public static ModConfig get() {
        return instance;
    }

    public static void load() {
        Path path = dir().resolve("config.json");
        try {
            Files.createDirectories(dir());
            if (Files.exists(path)) {
                ModConfig loaded = GSON.fromJson(Files.readString(path), ModConfig.class);
                if (loaded != null) instance = loaded;
            }
            instance.clamp();
            Files.writeString(path, GSON.toJson(instance));
        } catch (IOException | RuntimeException e) {
            instance = new ModConfig();
        }
    }

    public void clamp() {
        maxRadius = Math.max(1, Math.min(maxRadius, 48));
        scanBlocksPerTick = Math.max(256, scanBlocksPerTick);
        maxStacksPerTick = Math.max(1, maxStacksPerTick);
        maxMicrosPerTick = Math.max(100, maxMicrosPerTick);
        cooldownTicks = Math.max(0, cooldownTicks);
        if (blacklist == null) blacklist = new ArrayList<>();
        if (whitelist == null) whitelist = new ArrayList<>();
        if (categories == null) categories = defaultCategories();
    }
}
