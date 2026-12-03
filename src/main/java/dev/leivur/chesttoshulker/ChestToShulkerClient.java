package dev.leivur.chesttoshulker;

import com.mojang.blaze3d.platform.InputConstants;
import dev.leivur.chesttoshulker.group.GroupMode;
import dev.leivur.chesttoshulker.gui.OrganizeScreen;
import dev.leivur.chesttoshulker.net.ProgressPayload;
import dev.leivur.chesttoshulker.net.RequestPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class ChestToShulkerClient implements ClientModInitializer {
    private static KeyMapping runKey;
    private static KeyMapping panelKey;

    /** Last progress received from the server, for tests and the HUD message. */
    public static volatile ProgressPayload lastProgress;

    @Override
    public void onInitializeClient() {
        ClientPrefs.load();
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
                if (client.player != null) client.setScreenAndShow(new OrganizeScreen(client.gui.screen()));
            }
            while (runKey.consumeClick()) sendRequest();
        });

        // Button next to the inventory window.
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (!(screen instanceof InventoryScreen)) return;
            int x = (scaledWidth - 176) / 2 + 176 + 4;
            int y = (scaledHeight - 166) / 2 + 4;
            Button button = Button.builder(Component.translatable("chesttoshulker.button"),
                            b -> client.setScreenAndShow(new OrganizeScreen(screen)))
                    .bounds(x, y, 20, 20)
                    .tooltip(net.minecraft.client.gui.components.Tooltip.create(
                            Component.translatable("chesttoshulker.button.tooltip")))
                    .build();
            Screens.getWidgets(screen).add(button);
        });
    }

    public static void sendRequest() {
        if (!ClientPlayNetworking.canSend(RequestPayload.TYPE)) return;
        ClientPrefs p = ClientPrefs.get();
        ClientPlayNetworking.send(new RequestPayload(p.mode.ordinal(), p.radius, p.mixOverflow,
                trim(p.include), trim(p.exclude)));
    }

    private static String trim(String s) {
        return s.length() > 500 ? s.substring(0, 500) : s;
    }

    private static void showProgress(Minecraft client, ProgressPayload p) {
        lastProgress = p;
        String key = switch (p.state()) {
            case ProgressPayload.SCANNING -> "chesttoshulker.scanning";
            case ProgressPayload.MOVING -> "chesttoshulker.moving";
            case ProgressPayload.DONE -> "chesttoshulker.done";
            case ProgressPayload.CANCELLED -> "chesttoshulker.cancelled";
            default -> "chesttoshulker.no_space";
        };
        if (client.player != null) {
            client.gui.hud.setOverlayMessage(
                    Component.translatable(key, p.itemsMoved(), p.containersLeft(), p.leftover()), false);
        }
    }
}
