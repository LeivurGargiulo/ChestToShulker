package dev.leivur.chesttoshulker.group;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;

/** Maps a stack to the key of the shulker group it belongs in. */
public final class Grouper {
    public static final String MIXED_KEY = "*";

    private Grouper() {}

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
        if (stack.has(DataComponents.FOOD)) return "food";
        if (stack.isDamageableItem()) return "gear";
        if (stack.getItem() instanceof BlockItem) return "blocks";
        return "misc";
    }
}
