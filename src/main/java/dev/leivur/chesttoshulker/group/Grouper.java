package dev.leivur.chesttoshulker.group;

import dev.leivur.chesttoshulker.config.ModConfig;
import dev.leivur.chesttoshulker.filter.ItemMatcher;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Maps a stack to the key of the shulker group it belongs in. */
public final class Grouper {
    public static final String MIXED_KEY = "*";

    private record Rule(String name, ItemMatcher matcher) {}

    private static volatile List<Rule> rules = List.of();

    private Grouper() {}

    /** Recompile category rules from the config (call after config load). */
    public static void reload(ModConfig cfg) {
        List<Rule> out = new ArrayList<>();
        for (ModConfig.Category c : cfg.categories) {
            if (c == null || c.name == null || c.entries == null) continue;
            out.add(new Rule(c.name, ItemMatcher.parse(c.entries)));
        }
        rules = out;
    }

    public static String itemId(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    public static String key(ItemStack stack, GroupMode mode) {
        return switch (mode) {
            case PER_ITEM -> itemId(stack);
            case BY_CATEGORY -> category(stack);
            case MIXED -> MIXED_KEY;
        };
    }

    public static String category(ItemStack stack) {
        for (Rule r : rules) {
            if (r.matcher().matches(stack)) return r.name();
        }
        if (stack.has(DataComponents.FOOD)) return "food";
        if (stack.isDamageableItem()) return "gear";
        if (stack.getItem() instanceof BlockItem) return "blocks";
        return "misc";
    }
}
