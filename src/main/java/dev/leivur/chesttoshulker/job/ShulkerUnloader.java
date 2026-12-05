package dev.leivur.chesttoshulker.job;

import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;

import java.util.function.Predicate;

/** Reverse of the organize job: empties full shulker boxes of the inventory into an open container, in one go. */
public final class ShulkerUnloader {
    public static final int MAX_SHULKERS = 2;

    public enum Status { OK, NO_SHULKERS, CHEST_FULL }

    public record Result(Status status, int moved, int shulkers) {}

    private ShulkerUnloader() {}

    /**
     * Moves the contents of up to {@link #MAX_SHULKERS} full shulkers of {@code inv} into {@code chest}.
     * What does not fit stays in its shulker, so nothing is lost or duplicated.
     */
    public static Result unload(Container inv, Container chest, Predicate<ItemStack> allowed) {
        int moved = 0, used = 0;
        boolean leftover = false;
        for (int slot = StackPeeler.FIRST_SLOT; slot < StackPeeler.END_SLOT && used < MAX_SHULKERS; slot++) {
            ItemStack shulker = inv.getItem(slot);
            if (!ShulkerBin.isShulker(shulker)) continue;
            NonNullList<ItemStack> items = NonNullList.withSize(ShulkerBin.SIZE, ItemStack.EMPTY);
            shulker.getOrDefault(DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(items);
            if (!isFull(items)) continue;
            used++;
            boolean changed = false;
            for (int i = 0; i < items.size(); i++) {
                ItemStack s = items.get(i);
                if (s.isEmpty()) continue;
                if (!allowed.test(s)) { leftover = true; continue; }
                int before = s.getCount();
                ItemStack rest = insert(chest, s.copy());
                moved += before - rest.getCount();
                if (rest.getCount() != before) {
                    items.set(i, rest.isEmpty() ? ItemStack.EMPTY : rest);
                    changed = true;
                }
                if (!rest.isEmpty()) leftover = true;
            }
            if (changed) shulker.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(items));
        }
        if (moved > 0) {
            chest.setChanged();
            inv.setChanged();
        }
        Status st = used == 0 ? Status.NO_SHULKERS : (moved == 0 && leftover ? Status.CHEST_FULL : Status.OK);
        return new Result(st, moved, used);
    }

    private static boolean isFull(NonNullList<ItemStack> items) {
        for (ItemStack s : items) {
            if (s.isEmpty() || s.getCount() < s.getMaxStackSize()) return false;
        }
        return true;
    }

    /** Fills partial stacks first, then empty slots. Returns what did not fit. */
    private static ItemStack insert(Container chest, ItemStack stack) {
        int n = chest.getContainerSize();
        for (int i = 0; i < n && !stack.isEmpty(); i++) {
            ItemStack c = chest.getItem(i);
            if (c.isEmpty() || !ItemStack.isSameItemSameComponents(c, stack)) continue;
            int move = Math.min(c.getMaxStackSize() - c.getCount(), stack.getCount());
            if (move > 0) {
                c.grow(move);
                stack.shrink(move);
            }
        }
        for (int i = 0; i < n && !stack.isEmpty(); i++) {
            if (!chest.getItem(i).isEmpty() || !chest.canPlaceItem(i, stack)) continue;
            int move = Math.min(stack.getMaxStackSize(), stack.getCount());
            chest.setItem(i, stack.copyWithCount(move));
            stack.shrink(move);
        }
        return stack;
    }
}
