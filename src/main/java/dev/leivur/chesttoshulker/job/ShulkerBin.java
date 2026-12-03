package dev.leivur.chesttoshulker.job;

import dev.leivur.chesttoshulker.group.GroupMode;
import dev.leivur.chesttoshulker.group.Grouper;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.HashSet;
import java.util.Set;

/** Working copy of a shulker box item's 27 slots. Written back once per tick. */
public final class ShulkerBin {
    public static final int SIZE = 27;

    public final int inventorySlot;
    public final ItemStack shulker;
    private final NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
    private final Set<String> keys = new HashSet<>();
    private final GroupMode mode;
    private boolean dirty;
    private boolean touched;

    public ShulkerBin(int inventorySlot, ItemStack shulker, GroupMode mode) {
        this.inventorySlot = inventorySlot;
        this.shulker = shulker;
        this.mode = mode;
        ItemContainerContents contents = shulker.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        contents.copyInto(items);
        for (ItemStack s : items) {
            if (!s.isEmpty()) keys.add(Grouper.key(s, mode));
        }
    }

    public boolean isEmptyBin() {
        return keys.isEmpty();
    }

    public boolean isFull() {
        for (ItemStack s : items) {
            if (s.isEmpty() || s.getCount() < s.getMaxStackSize()) return false;
        }
        return true;
    }

    /** True if this bin is empty or only holds the given group. */
    public boolean accepts(String key) {
        return keys.isEmpty() || (keys.size() == 1 && keys.contains(key)) || mode == GroupMode.MIXED;
    }

    public boolean hasRoomFor(ItemStack stack) {
        for (ItemStack s : items) {
            if (s.isEmpty()) return true;
            if (s.getCount() < s.getMaxStackSize() && ItemStack.isSameItemSameComponents(s, stack)) return true;
        }
        return false;
    }

    /** Inserts as much as fits; returns what is left over. Fills partial stacks first. */
    public ItemStack insert(ItemStack stack) {
        ItemStack rest = stack.copy();
        for (int i = 0; i < SIZE && !rest.isEmpty(); i++) {
            ItemStack s = items.get(i);
            if (s.isEmpty() || !ItemStack.isSameItemSameComponents(s, rest)) continue;
            int space = s.getMaxStackSize() - s.getCount();
            int move = Math.min(space, rest.getCount());
            if (move > 0) {
                s.grow(move);
                rest.shrink(move);
                dirty = true;
            }
        }
        for (int i = 0; i < SIZE && !rest.isEmpty(); i++) {
            if (!items.get(i).isEmpty()) continue;
            int move = Math.min(rest.getMaxStackSize(), rest.getCount());
            items.set(i, rest.copyWithCount(move));
            rest.shrink(move);
            dirty = true;
        }
        if (dirty) {
            keys.add(Grouper.key(stack, mode));
            touched = true;
        }
        return rest;
    }

    /** True once something was put into this shulker during the run. */
    public boolean isTouched() {
        return touched;
    }

    /** How many different item types the shulker holds right now. */
    public int distinctItems() {
        return (int) items.stream().filter(s -> !s.isEmpty()).map(ItemStack::getItem).distinct().count();
    }

    public boolean isDirty() {
        return dirty;
    }

    public void writeBack() {
        if (!dirty) return;
        shulker.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
        dirty = false;
    }
}
