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
    private ItemStack shulker;
    private boolean usable = true;
    private final NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
    private final Set<String> keys = new HashSet<>();
    private final GroupMode mode;
    private boolean dirty;
    private boolean touched;

    public ShulkerBin(int inventorySlot, ItemStack shulker, GroupMode mode) {
        this.inventorySlot = inventorySlot;
        this.mode = mode;
        load(shulker);
    }

    /** True for a plain shulker box item stack (never a stack of several: they would share one contents list). */
    public static boolean isShulker(ItemStack s) {
        return !s.isEmpty() && s.getCount() == 1 && s.getItem() instanceof net.minecraft.world.item.BlockItem bi
                && bi.getBlock() instanceof net.minecraft.world.level.block.ShulkerBoxBlock;
    }

    private void load(ItemStack stack) {
        this.shulker = stack;
        this.usable = isShulker(stack);
        for (int i = 0; i < SIZE; i++) items.set(i, ItemStack.EMPTY);
        keys.clear();
        if (!usable) return;
        ItemContainerContents contents = stack.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        contents.copyInto(items);
        for (ItemStack s : items) {
            if (!s.isEmpty()) keys.add(Grouper.key(s, mode));
        }
    }

    /**
     * Re-reads the shulker from the player's inventory. The player (or Easy Shulker Boxes) may have changed its
     * contents, moved it or dropped it since the last tick; the real stack always wins. A shulker that is gone stops
     * being used, so nothing is ever written into a stale copy.
     */
    public void refresh(net.minecraft.world.entity.player.Inventory inv) {
        ItemStack current = inv.getItem(inventorySlot);
        load(current);
        dirty = false;
    }

    public boolean isUsable() {
        return usable;
    }

    public boolean isEmptyBin() {
        return usable && keys.isEmpty();
    }

    public boolean isFull() {
        if (!usable) return true;
        for (ItemStack s : items) {
            if (s.isEmpty() || s.getCount() < s.getMaxStackSize()) return false;
        }
        return true;
    }

    /** True if this bin is empty or only holds the given group. */
    public boolean accepts(String key) {
        return usable && keys.isEmpty() || (keys.size() == 1 && keys.contains(key)) || mode == GroupMode.MIXED;
    }

    public boolean hasRoomFor(ItemStack stack) {
        if (!usable) return false;
        for (ItemStack s : items) {
            if (s.isEmpty()) return true;
            if (s.getCount() < s.getMaxStackSize() && ItemStack.isSameItemSameComponents(s, stack)) return true;
        }
        return false;
    }

    /** Inserts as much as fits; returns what is left over. Fills partial stacks first. */
    public ItemStack insert(ItemStack stack) {
        ItemStack rest = stack.copy();
        if (!usable) return rest;
        int before = rest.getCount();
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
        if (rest.getCount() < before) { // something really went in (an earlier insert may have left dirty set)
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
        if (!dirty || !usable) return;
        shulker.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
        dirty = false;
    }
}
