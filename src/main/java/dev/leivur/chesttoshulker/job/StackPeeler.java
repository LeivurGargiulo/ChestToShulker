package dev.leivur.chesttoshulker.job;

import dev.leivur.chesttoshulker.group.GroupMode;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Takes empty shulker boxes out of Carpet stacks, one at a time, into free slots. Only the main inventory is used
 * (slots 9..35): never the hotbar, armor or offhand. Each peel moves exactly one item from the stack to the free slot,
 * so shulkers are neither lost nor created.
 */
public final class StackPeeler {
    public static final int FIRST_SLOT = 9;
    public static final int END_SLOT = 36;

    private final Container inv;
    private final List<ShulkerBin> bins;
    private final GroupMode mode;

    public StackPeeler(Container inv, List<ShulkerBin> bins, GroupMode mode) {
        this.inv = inv;
        this.bins = bins;
        this.mode = mode;
    }

    public static boolean inRange(int slot) {
        return slot >= FIRST_SLOT && slot < END_SLOT;
    }

    public boolean hasStacks() {
        for (int i = FIRST_SLOT; i < END_SLOT; i++) {
            if (ShulkerBin.isStackedEmpty(inv.getItem(i))) return true;
        }
        return false;
    }

    /**
     * Peels one shulker into a free slot and returns a bin for it, or null if there is no stack or no free slot. The
     * rest of the stack stays where it is; when only one is left it becomes a normal bin in place.
     */
    public ShulkerBin peel() {
        for (int i = FIRST_SLOT; i < END_SLOT; i++) {
            ItemStack stack = inv.getItem(i);
            if (!ShulkerBin.isStackedEmpty(stack)) continue;
            int free = -1;
            for (int j = FIRST_SLOT; j < END_SLOT; j++) {
                if (inv.getItem(j).isEmpty()) {
                    free = j;
                    break;
                }
            }
            if (free < 0) return null;
            inv.setItem(free, stack.copyWithCount(1));
            stack.shrink(1);
            if (stack.getCount() == 1) bins.add(new ShulkerBin(i, stack, mode)); // last one: usable where it is
            ShulkerBin bin = new ShulkerBin(free, inv.getItem(free), mode);
            bins.add(bin);
            inv.setChanged();
            return bin;
        }
        return null;
    }
}
