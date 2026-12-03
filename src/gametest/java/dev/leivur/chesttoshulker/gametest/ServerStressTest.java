package dev.leivur.chesttoshulker.gametest;

import dev.leivur.chesttoshulker.ChestToShulker;
import dev.leivur.chesttoshulker.data.ModConfig;
import dev.leivur.chesttoshulker.filter.ItemMatcher;
import dev.leivur.chesttoshulker.group.GroupMode;
import dev.leivur.chesttoshulker.job.OrganizeJob;
import dev.leivur.chesttoshulker.net.ProgressPayload;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.FakePlayer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Headless dedicated-server stress test (run with {@code ./gradlew runServerTest}).
 * Builds 432 chests, runs the real job through the real tick loop and checks conservation,
 * grouping and tick time. Exits 0 on success, 1 on failure.
 */
public class ServerStressTest implements ModInitializer {
    private static final long MAX_TICK_NANOS = 50_000_000L;

    private enum Stage { WAIT, RUN_1, RUN_2, RUN_3, DONE }

    private final List<String> log = new ArrayList<>();
    private Stage stage = Stage.WAIT;
    private int waitTicks;
    private ServerPlayer player;
    private List<Container> chests;
    private Map<String, Long> before;
    private final AtomicReference<ProgressPayload> last = new AtomicReference<>();
    private long maxJobTick;
    private int jobTicks;
    private long startTick;
    private boolean failed;

    @Override
    public void onInitialize() {
        if (!Boolean.getBoolean("chesttoshulker.servertest")) return;
        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            ModConfig.get().maxRadius = 12;
            ModConfig.get().maxStacksPerTick = 64;
            ModConfig.get().maxMicrosPerTick = 1500;
        });
        ServerTickEvents.START_SERVER_TICK.register(server -> startTick = System.nanoTime());
        ServerTickEvents.END_SERVER_TICK.register(this::tick);
    }

    private void tick(MinecraftServer server) {
        long dt = System.nanoTime() - startTick;
        try {
            switch (stage) {
                case WAIT -> {
                    if (++waitTicks < 40) return;
                    ServerLevel level = server.overworld();
                    BlockPos center = StressSupport.groundCenter(level, 1000, 1000);
                    player = FakePlayer.get(level);
                    player.setPos(center.getX() + 0.5, center.getY(), center.getZ() + 0.5);
                    chests = StressSupport.buildChests(level, center, 12, 3, 42L);
                    log("chests built: " + chests.size());
                    stage = Stage.RUN_1;
                    prepareRun(1, 30);
                }
                case RUN_1 -> checkRun(server, dt, 1, Stage.RUN_2);
                case RUN_2 -> checkRun(server, dt, 2, Stage.RUN_3);
                case RUN_3 -> checkRun(server, dt, 3, Stage.DONE);
                case DONE -> {}
            }
        } catch (Throwable t) {
            log("EXCEPTION: " + t);
            for (StackTraceElement e : t.getStackTrace()) log("  at " + e);
            failed = true;
            finish();
        }
    }

    private void prepareRun(int run, int shulkers) {
        if (run > 1) refill();
        StressSupport.giveShulkers(player, shulkers);
        before = StressSupport.count(chests, player);
        last.set(null);
        maxJobTick = 0;
        jobTicks = 0;
        GroupMode mode = run == 3 ? GroupMode.MIXED : GroupMode.PER_ITEM;
        boolean mix = false;
        log("run " + run + ": mode=" + mode + " shulkers=" + shulkers + " items=" + before.values().stream().mapToLong(l -> l).sum());
        ChestToShulker.startJob(player, new OrganizeJob.Options(mode, 12, mix, ItemMatcher.NONE, ItemMatcher.NONE),
                last::set);
    }

    private void refill() {
        // restore chest contents deterministically by rebuilding (same seed, same positions)
        ServerLevel level = (ServerLevel) player.level();
        BlockPos c = player.blockPosition();
        chests = StressSupport.buildChests(level, c, 12, 3, 42L);
    }

    private void checkRun(MinecraftServer server, long tickNanos, int run, Stage next) {
        jobTicks++;
        maxJobTick = Math.max(maxJobTick, tickNanos);
        if (ChestToShulker.hasJob(player.getUUID())) {
            if (jobTicks > 20 * 120) fail("job did not finish in 2 minutes");
            return;
        }
        ProgressPayload p = last.get();
        Map<String, Long> after = StressSupport.count(chests, player);
        boolean conserved = before.equals(after);
        log("run " + run + ": state=" + (p == null ? "none" : p.state()) + " moved=" + (p == null ? 0 : p.itemsMoved())
                + " leftover=" + (p == null ? 0 : p.leftover()) + " ticks=" + jobTicks
                + " maxTickMs=" + String.format("%.2f", maxJobTick / 1e6)
                + " chestItemsLeft=" + StressSupport.chestItems(chests) + " conserved=" + conserved
                + " maxTypesPerShulker=" + StressSupport.maxTypesPerShulker(player)
                + (p == null ? "" : " chests=" + p.chests() + " shulkers=" + p.shulkers() + " mixed=" + p.mixed()));
        if (!conserved) fail("run " + run + ": items lost or duplicated\n before=" + before + "\n after=" + after);
        if (maxJobTick > MAX_TICK_NANOS) fail("run " + run + ": tick exceeded 50ms");
        if (p == null) fail("run " + run + ": no progress reported");
        if (StressSupport.chestItems(chests) != 0) {
            java.util.Map<String, Integer> byLayer = new java.util.TreeMap<>();
            for (Container c : chests) {
                if (c instanceof net.minecraft.world.level.block.entity.BlockEntity be && !c.isEmpty()) {
                    BlockPos bp = be.getBlockPos();
                    byLayer.merge("dy=" + (bp.getY() - player.blockPosition().getY()) + " dx>0=" + (bp.getX() > player.blockPosition().getX()) + " dz>0=" + (bp.getZ() > player.blockPosition().getZ()), 1, Integer::sum);
                }
            }
            log("non-empty chests by position: " + byLayer + " player=" + player.blockPosition());
        }
        if (p != null && p.itemsMoved() > 0 && (p.chests() < 1 || p.shulkers() < 1)) fail("run " + run + ": counters empty");
        if (p != null && run <= 2 && p.mixed()) fail("run " + run + ": reported mixed in PER_ITEM mode");
        if (p != null && run == 3 && !p.mixed()) fail("run 3: should report mixed items");
        if (run == 1) {
            if (p.chests() < 300) fail("run 1: expected chests close to 432, got " + p.chests());
            if (p.state() != ProgressPayload.DONE) fail("run 1 should fit everything, state=" + p.state());
            if (StressSupport.chestItems(chests) != 0) fail("run 1: chests not empty");
            if (StressSupport.maxTypesPerShulker(player) != 1) fail("run 1: shulkers were mixed in PER_ITEM mode");
        }
        if (run == 2) {
            if (p.state() != ProgressPayload.NO_SPACE) fail("run 2 should run out of space, state=" + p.state());
            if (p.shulkers() != 2 || p.leftover() <= 0) fail("run 2: expected 2 shulkers and leftovers");
            if (StressSupport.maxTypesPerShulker(player) != 1) fail("run 2: mixing without mix flag");
        }
        if (run == 3 && p.state() != ProgressPayload.DONE) fail("run 3 (mixed, 30 shulkers) should fit, state=" + p.state());
        if (failed) {
            finish();
            return;
        }
        if (next == Stage.DONE) {
            finish();
            return;
        }
        stage = next;
        prepareRun(run + 1, run == 1 ? 2 : 30);
    }

    private void fail(String msg) {
        failed = true;
        log("FAIL: " + msg);
    }

    private void log(String s) {
        log.add(s);
        System.out.println("[ServerStressTest] " + s);
    }

    private void finish() {
        stage = Stage.DONE;
        log(failed ? "RESULT: FAILED" : "RESULT: PASSED");
        try {
            Path out = FabricLoader.getInstance().getGameDir().resolve("../servertest-result.txt").normalize();
            Files.write(out, log);
        } catch (Exception ignored) {
        }
        System.out.flush();
        Runtime.getRuntime().halt(failed ? 1 : 0);
    }
}
