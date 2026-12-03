package dev.leivur.chesttoshulker.gui;

import dev.leivur.chesttoshulker.ChestToShulkerClient;
import dev.leivur.chesttoshulker.ClientPrefs;
import dev.leivur.chesttoshulker.group.GroupMode;
import dev.leivur.chesttoshulker.net.CancelPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Panel opened from the inventory button: mode, radius, mixing, item filters, start/stop. */
public class OrganizeScreen extends Screen {
    private final Screen parent;
    private EditBox includeBox;
    private EditBox excludeBox;

    public OrganizeScreen(Screen parent) {
        super(Component.translatable("chesttoshulker.panel.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        ClientPrefs p = ClientPrefs.get();
        int w = 200;
        int x = this.width / 2 - w / 2;
        int y = this.height / 2 - 82;

        Button modeBtn = Button.builder(modeText(p.mode), b -> {
            p.mode = GroupMode.byOrdinal(p.mode.ordinal() + 1);
            b.setMessage(modeText(p.mode));
        }).bounds(x, y, w, 20).build();
        this.addRenderableWidget(modeBtn);

        this.addRenderableWidget(new AbstractSliderButton(x, y + 24, w, 20, radiusText(p.radius), (p.radius - 1) / 47.0) {
            @Override
            protected void updateMessage() {
                this.setMessage(radiusText(1 + (int) Math.round(this.value * 47)));
            }

            @Override
            protected void applyValue() {
                p.radius = 1 + (int) Math.round(this.value * 47);
            }
        });

        this.addRenderableWidget(Button.builder(mixText(p.mixOverflow), b -> {
            p.mixOverflow = !p.mixOverflow;
            b.setMessage(mixText(p.mixOverflow));
        }).bounds(x, y + 48, w, 20).build());

        includeBox = new EditBox(this.font, x, y + 84, w, 20, Component.translatable("chesttoshulker.panel.include"));
        includeBox.setMaxLength(500);
        includeBox.setHint(Component.translatable("chesttoshulker.panel.include_hint"));
        includeBox.setValue(p.include);
        this.addRenderableWidget(includeBox);

        excludeBox = new EditBox(this.font, x, y + 120, w, 20, Component.translatable("chesttoshulker.panel.exclude"));
        excludeBox.setMaxLength(500);
        excludeBox.setHint(Component.translatable("chesttoshulker.panel.exclude_hint"));
        excludeBox.setValue(p.exclude);
        this.addRenderableWidget(excludeBox);

        this.addRenderableWidget(Button.builder(Component.translatable("chesttoshulker.panel.start"), b -> {
            savePrefs();
            ChestToShulkerClient.sendRequest();
            onClose();
        }).bounds(x, y + 148, 98, 20).build());
        this.addRenderableWidget(Button.builder(Component.translatable("chesttoshulker.panel.stop"), b -> {
            if (ClientPlayNetworking.canSend(CancelPayload.TYPE)) ClientPlayNetworking.send(new CancelPayload());
        }).bounds(x + 102, y + 148, 98, 20).build());
    }

    private void savePrefs() {
        ClientPrefs p = ClientPrefs.get();
        p.include = includeBox.getValue();
        p.exclude = excludeBox.getValue();
        ClientPrefs.save();
    }

    private static Component modeText(GroupMode m) {
        return Component.translatable("chesttoshulker.panel.mode",
                Component.translatable("chesttoshulker.mode." + m.name().toLowerCase()));
    }

    private static Component radiusText(int r) {
        return Component.translatable("chesttoshulker.panel.radius", r);
    }

    private static Component mixText(boolean on) {
        return Component.translatable(on ? "chesttoshulker.panel.mix_on" : "chesttoshulker.panel.mix_off");
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor gfx, int mouseX, int mouseY, float delta) {
        super.extractRenderState(gfx, mouseX, mouseY, delta);
        int x = this.width / 2 - 100;
        int y = this.height / 2 - 82;
        gfx.centeredText(this.font, this.title, this.width / 2, y - 16, 0xFFFFFFFF);
        gfx.text(this.font, Component.translatable("chesttoshulker.panel.include"), x, y + 74, 0xFFAAAAAA);
        gfx.text(this.font, Component.translatable("chesttoshulker.panel.exclude"), x, y + 110, 0xFFAAAAAA);
    }

    @Override
    public void onClose() {
        savePrefs();
        Minecraft.getInstance().setScreenAndShow(parent);
    }
}
