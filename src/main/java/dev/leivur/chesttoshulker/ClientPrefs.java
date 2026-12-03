package dev.leivur.chesttoshulker;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.leivur.chesttoshulker.group.GroupMode;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Per-player panel settings, saved to config/chesttoshulker-client.json. */
public final class ClientPrefs {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static ClientPrefs instance = new ClientPrefs();

    public GroupMode mode = GroupMode.PER_ITEM;
    public int radius = 8;
    public boolean mixOverflow = false;
    /** Only move these (empty = everything). Entries like minecraft:stone or #minecraft:logs. */
    public String include = "";
    /** Never move these. */
    public String exclude = "";

    public static ClientPrefs get() {
        return instance;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("chesttoshulker-client.json");
    }

    public static void load() {
        try {
            if (Files.exists(path())) {
                ClientPrefs p = GSON.fromJson(Files.readString(path()), ClientPrefs.class);
                if (p != null) instance = p;
            }
        } catch (IOException | RuntimeException ignored) {
            instance = new ClientPrefs();
        }
        if (instance.mode == null) instance.mode = GroupMode.PER_ITEM;
        if (instance.include == null) instance.include = "";
        if (instance.exclude == null) instance.exclude = "";
        instance.radius = Math.max(1, Math.min(instance.radius, 48));
    }

    public static void save() {
        try {
            Files.writeString(path(), GSON.toJson(instance));
        } catch (IOException ignored) {
        }
    }
}
