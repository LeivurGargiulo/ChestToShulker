package dev.leivur.chesttoshulker.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Server-side limits. The client can never exceed these. */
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
    /** Item ids that are never moved. */
    public List<String> itemBlacklist = new ArrayList<>();

    public static ModConfig get() {
        return instance;
    }

    public static void load() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve("chesttoshulker.json");
        try {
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
        if (itemBlacklist == null) itemBlacklist = new ArrayList<>();
    }
}
