package dev.leivur.chesttoshulker;

import com.mojang.blaze3d.platform.InputConstants;
import dev.leivur.chesttoshulker.group.GroupMode;
import dev.leivur.chesttoshulker.net.ProgressPayload;
import dev.leivur.chesttoshulker.net.RequestPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class ChestToShulkerClient implements ClientModInitializer {
    public static GroupMode mode = GroupMode.PER_ITEM;
    public static int radius = 8;
    public static boolean mixOverflow = false;

    private static KeyMapping runKey;
    private static KeyMapping modeKey;

    @Override
    public void onInitializeClient() {
        KeyMapping.Category category =
                KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ChestToShulker.MOD_ID, "main"));
        runKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.chesttoshulker.run",
                InputConstants.Type.KEYBOARD, InputConstants.KEY_G, category));
        modeKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.chesttoshulker.mode",
                InputConstants.Type.KEYBOARD, InputConstants.KEY_H, category));

        ClientPlayNetworking.registerGlobalReceiver(ProgressPayload.TYPE, (payload, context) ->
                context.client().execute(() -> showProgress(context.client(), payload)));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (modeKey.consumeClick()) {
                mode = GroupMode.byOrdinal(mode.ordinal() + 1);
                actionbar(client, Component.translatable("chesttoshulker.mode." + mode.name().toLowerCase()));
            }
            while (runKey.consumeClick()) {
                if (client.player != null && ClientPlayNetworking.canSend(RequestPayload.TYPE)) {
                    ClientPlayNetworking.send(new RequestPayload(mode.ordinal(), radius, mixOverflow));
                }
            }
        });
    }

    private static void actionbar(Minecraft client, Component text) {
        if (client.player != null) client.gui.hud.setOverlayMessage(text, false);
    }

    private static void showProgress(Minecraft client, ProgressPayload p) {
        String key = switch (p.state()) {
            case ProgressPayload.SCANNING -> "chesttoshulker.scanning";
            case ProgressPayload.MOVING -> "chesttoshulker.moving";
            case ProgressPayload.DONE -> "chesttoshulker.done";
            case ProgressPayload.CANCELLED -> "chesttoshulker.cancelled";
            default -> "chesttoshulker.no_space";
        };
        actionbar(client, Component.translatable(key, p.itemsMoved(), p.containersLeft(), p.leftover()));
    }
}
