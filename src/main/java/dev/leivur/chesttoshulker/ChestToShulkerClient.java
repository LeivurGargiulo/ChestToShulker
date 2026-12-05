package dev.leivur.chesttoshulker;

import com.mojang.blaze3d.platform.InputConstants;
import dev.leivur.chesttoshulker.data.ClientConfig;
import dev.leivur.chesttoshulker.data.Lang;
import dev.leivur.chesttoshulker.gui.OrganizeScreen;
import dev.leivur.chesttoshulker.gui.ResultText;
import dev.leivur.chesttoshulker.gui.ResultToast;
import dev.leivur.chesttoshulker.mixin.AbstractContainerScreenAccessor;
import dev.leivur.chesttoshulker.net.ProgressPayload;
import dev.leivur.chesttoshulker.net.RequestPayload;
import dev.leivur.chesttoshulker.net.UnloadPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class ChestToShulkerClient implements ClientModInitializer {
    private static final int BUTTON_SIZE = 20;

    private static KeyMapping runKey;
    private static KeyMapping panelKey;

    /** Last progress received from the server, for tests and the HUD message. */
    public static volatile ProgressPayload lastProgress;

    @Override
    public void onInitializeClient() {
        ClientConfig.load();
        KeyMapping.Category category =
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ChestToShulker.MOD_ID, "main"));
        runKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.chesttoshulker.run",
                InputConstants.Type.KEYBOARD, InputConstants.KEY_G, category));
        panelKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.chesttoshulker.panel",
                InputConstants.Type.KEYBOARD, InputConstants.KEY_H, category));

        ClientPlayNetworking.registerGlobalReceiver(ProgressPayload.TYPE, (payload, context) ->
                context.client().execute(() -> showProgress(context.client(), payload)));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (panelKey.consumeClick()) {
                if (client.player != null) openPanel(client);
            }
            while (runKey.consumeClick()) sendRequest();
        });

        // Button outside the inventory window, left side, aligned with its top edge.
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen cs
                    && cs.getMenu() instanceof net.minecraft.world.inventory.ChestMenu) {
                SpriteIconButton unload = SpriteIconButton.builder(Lang.t("unload.tooltip"),
                                b -> sendUnload(), true)
                        .size(BUTTON_SIZE, BUTTON_SIZE)
                        .sprite(Identifier.fromNamespaceAndPath(ChestToShulker.MOD_ID, "unload"), 16, 16)
                        .build();
                unload.setTooltip(Tooltip.create(Lang.t("unload.tooltip")));
                UiButtons.add(screen, ChestToShulker.MOD_ID + ":unload", "chesttoshulker.screen_button.unload",
                        unload, () -> defaultPos(screen), true);
                return;
            }
            if (!(screen instanceof InventoryScreen)) return;
            SpriteIconButton button = SpriteIconButton.builder(Lang.t("button.tooltip"),
                            b -> sendRequest(), true)
                    .size(BUTTON_SIZE, BUTTON_SIZE)
                    .sprite(Identifier.fromNamespaceAndPath(ChestToShulker.MOD_ID, "organize"), 16, 16)
                    .build();
            button.setTooltip(Tooltip.create(Lang.t("button.tooltip")));
            // The window slides sideways when the recipe book opens, so the default spot is asked every frame.
            // The player can hide or drag it (Mod Menu, LeivurUI, "Screen buttons").
            UiButtons.add(screen, ChestToShulker.MOD_ID + ":organize", "chesttoshulker.screen_button.organize",
                    button, () -> defaultPos(screen));
        });
    }

    private static int[] defaultPos(Screen screen) {
        AbstractContainerScreenAccessor window = (AbstractContainerScreenAccessor) screen;
        return new int[]{Math.max(2, window.chesttoshulker$leftPos() - BUTTON_SIZE - 2), window.chesttoshulker$topPos()};
    }

    public static void sendUnload() {
        if (ClientPlayNetworking.canSend(UnloadPayload.TYPE)) ClientPlayNetworking.send(new UnloadPayload());
    }

    public static void sendRequest() {
        if (!ClientPlayNetworking.canSend(RequestPayload.TYPE)) return;
        ClientConfig p = ClientConfig.get();
        ClientPlayNetworking.send(new RequestPayload(p.mode.ordinal(), p.radius, p.mixOverflow,
                trim(p.include), trim(p.exclude)));
    }

    private static String trim(String s) {
        return s.length() > 500 ? s.substring(0, 500) : s;
    }

    /** The panel needs LeivurUI; without it say so instead of crashing. */
    private static void openPanel(Minecraft client) {
        if (!net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("leivurui")) {
            client.player.sendOverlayMessage(dev.leivur.chesttoshulker.data.Lang.t("need_leivurui"));
            return;
        }
        client.setScreenAndShow(new OrganizeScreen(client.gui.screen()));
    }

    private static void showProgress(Minecraft client, ProgressPayload p) {
        lastProgress = p;
        boolean finished = p.state() >= ProgressPayload.DONE;
        if (finished) {
            if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("leivurui")) {
                ResultToast.show(client, p);
            } else if (client.player != null && ClientConfig.get().showToast) {
                // no LeivurUI: no toast, say it in the action bar instead
                client.gui.hud.setOverlayMessage(Component.literal(ResultText.message(p).replace('\n', ' ')), false);
            }
            return;
        }
        if (client.player != null && ClientConfig.get().showToast) {
            String key = p.state() == ProgressPayload.SCANNING ? "progress.scanning" : "progress.moving";
            client.gui.hud.setOverlayMessage(Lang.t(key, p.itemsMoved(), p.containersLeft()), false);
        }
    }
}
