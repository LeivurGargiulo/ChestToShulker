package dev.leivur.chesttoshulker.job;

import dev.leivur.chesttoshulker.data.ModConfig;
import dev.leivur.chesttoshulker.group.GroupMode;
import dev.leivur.chesttoshulker.group.Grouper;
import dev.leivur.chesttoshulker.net.ProgressPayload;
import dev.leivur.chesttoshulker.filter.ItemMatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BaseContainerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

/**
 * One player's organize run. Phases: SCAN (incremental) -> MOVE (time-budgeted batches).
 * Only touched from the server thread.
 */
public final class OrganizeJob {
    private enum Phase { SCAN, MOVE, FINISHED }

    private record Ref(Container container, int slot, String sortKey) {}

    /** Player-chosen limits for one run. Matchers are never null. */
    public record Options(GroupMode mode, int radius, boolean mixOverflow, ItemMatcher include, ItemMatcher exclude) {}

    private final ServerPlayer player;
    private final Consumer<ProgressPayload> reporter;
    private final ItemMatcher serverBlack;
    private final ItemMatcher serverWhite;
    private final ItemMatcher include;
    private final ItemMatcher exclude;
    private final ServerLevel level;
    private final GroupMode mode;
    private final boolean mixOverflow;
    private final BlockPos center;
    private final int radius;
    private final ModConfig cfg = ModConfig.get();

    private Phase phase = Phase.SCAN;
    private int scanCursor;
    private final int side;
    private final List<Container> sources = new ArrayList<>();
    private List<Ref> refs;
    private int refCursor;
    private List<ShulkerBin> bins;
    private BinPlanner planner;
    private int moved;
    private int leftover;
    private final Set<Container> usedChests = new HashSet<>();
    private int lastReport;

    public OrganizeJob(ServerPlayer player, Options o, Consumer<ProgressPayload> reporter) {
        this.player = player;
        this.reporter = reporter;
        this.level = player.level();
        this.mode = o.mode();
        this.mixOverflow = o.mixOverflow();
        this.include = o.include();
        this.exclude = o.exclude();
        this.serverBlack = ItemMatcher.parse(cfg.blacklist);
        this.serverWhite = ItemMatcher.parse(cfg.whitelist);
        this.center = player.blockPosition();
        this.radius = Math.max(1, Math.min(o.radius(), cfg.maxRadius));
        this.side = this.radius * 2 + 1;
    }

    public boolean isFinished() {
        return phase == Phase.FINISHED;
    }

    public void cancel() {
        if (phase == Phase.FINISHED) return;
        finishMove();
        finish(ProgressPayload.CANCELLED);
    }

    /** Called once per server tick. */
    public void tick() {
        if (phase == Phase.FINISHED) return;
        if (!player.isAlive() || player.level() != level
                || player.blockPosition().distSqr(center) > (double) (radius + 8) * (radius + 8)) {
            cancel();
            return;
        }
        if (phase == Phase.SCAN) scanStep();
        if (phase == Phase.MOVE) moveStep();
    }

    private void scanStep() {
        long total = (long) side * side * side;
        int budget = cfg.scanBlocksPerTick;
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        while (budget-- > 0 && scanCursor < total) {
            int i = scanCursor++;
            int x = i % side - radius;
            int y = (i / side) % side - radius;
            int z = i / (side * side) - radius;
            pos.set(center.getX() + x, center.getY() + y, center.getZ() + z);
            if (!level.hasChunkAt(pos)) continue;
            BlockEntity be = level.getBlockEntity(pos);
            if (be instanceof Container c && acceptSource(be, pos)) sources.add(c);
        }
        if (scanCursor >= total) {
            startMove();
        } else if (level.getGameTime() % 10 == 0) {
            report(ProgressPayload.SCANNING);
        }
    }

    private boolean acceptSource(BlockEntity be, BlockPos pos) {
        if (be instanceof ShulkerBoxBlockEntity) return cfg.includePlacedShulkers;
        if (be instanceof BaseContainerBlockEntity b && !b.canOpen(player)) return false;
        if (level.getBlockState(pos).getBlock() instanceof ChestBlock && ChestBlock.isChestBlockedAt(level, pos)) {
            return false;
        }
        return player.mayInteract(level, pos);
    }

    private void startMove() {
        bins = new ArrayList<>();
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && isShulker(s)) bins.add(new ShulkerBin(i, s, mode));
        }
        planner = new BinPlanner(bins, mode, mixOverflow);
        refs = new ArrayList<>();
        for (Container c : sources) {
            for (int slot = 0; slot < c.getContainerSize(); slot++) {
                ItemStack s = c.getItem(slot);
                if (s.isEmpty() || !movable(s)) continue;
                refs.add(new Ref(c, slot, Grouper.key(s, mode) + "|" + Grouper.itemId(s)));
            }
        }
        refs.sort(Comparator.comparing(Ref::sortKey));
        phase = Phase.MOVE;
        if (bins.isEmpty() || refs.isEmpty()) {
            finish(bins.isEmpty() ? ProgressPayload.NO_SPACE : ProgressPayload.DONE);
        }
    }

    private static boolean isShulker(ItemStack s) {
        return s.getItem() instanceof net.minecraft.world.item.BlockItem bi
                && bi.getBlock() instanceof net.minecraft.world.level.block.ShulkerBoxBlock;
    }

    private boolean movable(ItemStack s) {
        if (isShulker(s)) return false;
        if (serverBlack.matches(s) || exclude.matches(s)) return false;
        if (!serverWhite.isEmpty() && !serverWhite.matches(s)) return false;
        return include.isEmpty() || include.matches(s);
    }

    private void moveStep() {
        long deadline = System.nanoTime() + cfg.maxMicrosPerTick * 1000L;
        int stacks = 0;
        while (refCursor < refs.size() && stacks < cfg.maxStacksPerTick && System.nanoTime() < deadline) {
            Ref r = refs.get(refCursor++);
            ItemStack s = r.container().getItem(r.slot());
            if (s.isEmpty()) continue;
            stacks++;
            int before = s.getCount();
            ItemStack rest = planner.place(s);
            int done = before - rest.getCount();
            if (done > 0) {
                moved += done;
                r.container().setItem(r.slot(), rest.isEmpty() ? ItemStack.EMPTY : rest);
                r.container().setChanged();
                usedChests.add(r.container());
            }
            leftover += rest.getCount();
        }
        flushBins();
        if (refCursor >= refs.size()) {
            finish(leftover > 0 ? ProgressPayload.NO_SPACE : ProgressPayload.DONE);
        } else if (level.getGameTime() - lastReport >= 10) {
            report(ProgressPayload.MOVING);
        }
    }

    private void flushBins() {
        boolean any = false;
        for (ShulkerBin b : bins) {
            if (b.isDirty()) {
                b.writeBack();
                any = true;
            }
        }
        if (any) {
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
        }
    }

    private void finishMove() {
        if (bins != null) flushBins();
    }

    private void finish(int state) {
        finishMove();
        phase = Phase.FINISHED;
        report(state);
    }

    private void report(int state) {
        lastReport = (int) level.getGameTime();
        int left = refs == null ? sources.size() : refs.size() - refCursor;
        int shulkers = 0;
        boolean mixed = false;
        if (bins != null) {
            for (ShulkerBin b : bins) {
                if (!b.isTouched()) continue;
                shulkers++;
                mixed |= b.distinctItems() > 1;
            }
        }
        reporter.accept(new ProgressPayload(state, moved, Math.max(0, left), leftover, usedChests.size(), shulkers,
                mixed));
    }
}
