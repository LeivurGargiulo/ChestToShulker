package dev.leivur.chesttoshulker.gametest;

import dev.leivur.chesttoshulker.ChestToShulkerClient;
import dev.leivur.chesttoshulker.data.ClientConfig;
import dev.leivur.chesttoshulker.net.ProgressPayload;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestSingleplayerContext;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;

import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

/** Windowed test: inventory button -> panel -> Start -> progress -> verified contents. */
public class PanelGameTest implements FabricClientGameTest {
    @Override
    public void runTest(ClientGameTestContext context) {
        try (TestSingleplayerContext world = context.worldBuilder().create()) {
            context.waitTicks(40);
            AtomicReference<List<Container>> chests = new AtomicReference<>();
            AtomicReference<Map<String, Long>> before = new AtomicReference<>();

            world.getServer().runOnServer(server -> {
                ServerPlayer p = server.getPlayerList().getPlayers().get(0);
                ServerLevel level = (ServerLevel) p.level();
                chests.set(StressSupport.buildChests(level, p.blockPosition(), 8, 2, 7L));
                StressSupport.giveShulkers(p, 12);
                before.set(StressSupport.count(chests.get(), p));
            });
            context.waitTicks(10);

            // Open the inventory and show the button next to it.
            context.getInput().pressKey(options -> options.keyInventory);
            context.waitTicks(5);
            context.takeScreenshot("1-inventory-with-button");

            context.clickScreenButton("S");
            context.waitTicks(5);
            context.takeScreenshot("2-panel");

            // The mode picker is a dropdown drawn over the panel.
            context.clickScreenButton("Mode: One item per shulker ▼");
            context.waitTicks(3);
            context.takeScreenshot("3-mode-dropdown");
            context.runOnClient(mc -> mc.gui.screen().onClose());
            context.waitTicks(3);

            // Options screen in English and Spanish.
            context.clickScreenButton("Options...");
            context.waitTicks(3);
            context.takeScreenshot("4-options-english");
            context.runOnClient(mc -> ClientConfig.get().language = ClientConfig.Language.SPANISH);
            context.runOnClient(mc -> mc.gui.screen().onClose());
            context.waitTicks(3);
            context.takeScreenshot("5-panel-spanish");
            context.runOnClient(mc -> ClientConfig.get().language = ClientConfig.Language.ENGLISH);
            context.runOnClient(mc -> mc.setScreenAndShow(mc.gui.screen())); // re-init the panel in English
            context.waitTicks(3);

            context.clickScreenButton("Start");
            context.waitTicks(15);
            context.takeScreenshot("6-toast-while-running");
            context.waitFor(mc -> {
                ProgressPayload p = ChestToShulkerClient.lastProgress;
                return p != null && p.state() >= ProgressPayload.DONE;
            }, 1200);
            context.waitTicks(5);
            context.takeScreenshot("7-result-toast");

            world.getServer().runOnServer(server -> {
                ServerPlayer p = server.getPlayerList().getPlayers().get(0);
                Map<String, Long> after = StressSupport.count(chests.get(), p);
                if (!before.get().equals(after)) throw new AssertionError("items lost: " + before.get() + " vs " + after);
                if (StressSupport.chestItems(chests.get()) != 0) throw new AssertionError("chests not empty");
                if (StressSupport.maxTypesPerShulker(p) != 1) throw new AssertionError("mixed shulker in PER_ITEM mode");
            });
        }
    }
}
