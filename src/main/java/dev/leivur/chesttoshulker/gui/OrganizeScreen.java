package dev.leivur.chesttoshulker.gui;

import dev.leivur.chesttoshulker.ChestToShulkerClient;
import dev.leivur.chesttoshulker.data.ClientConfig;
import dev.leivur.chesttoshulker.data.Lang;
import dev.leivur.chesttoshulker.group.GroupMode;
import dev.leivur.chesttoshulker.net.CancelPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Panel opened from the inventory button: mode, radius, mixing, item filters, start and stop. */
public class OrganizeScreen extends Screen {
    private final Screen parent;
    private EditBox includeBox;
    private EditBox excludeBox;

    public OrganizeScreen(Screen parent) {
        super(Component.literal("ChestToShulker"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        ClientConfig c = ClientConfig.get();
        int left = this.width / 2 - 155;
        int right = this.width / 2 + 5;
        int y = 30;
        int step = 22;

        this.addRenderableWidget(Button.builder(modeText(c.mode), b -> {
            saveText(); // the dropdown rebuilds this screen from the saved state when it closes
            List<DropdownScreen.Option<GroupMode>> options = new ArrayList<>();
            for (GroupMode m : GroupMode.values()) options.add(new DropdownScreen.Option<>(modeName(m), m));
            this.minecraft.setScreenAndShow(new DropdownScreen<>(this, left, y, 150, options, c.mode, v -> {
                c.mode = v;
                ClientConfig.save();
            }));
        }).bounds(left, y, 150, 20).build());

        this.addRenderableWidget(new ConfigSlider(right, y, Lang.s("panel.radius"), 1, c.radius,
                t -> 1 + t * 47, v -> (v - 1) / 47, v -> Lang.s("panel.blocks", (int) v), v -> c.radius = (int) v));

        this.addRenderableWidget(Button.builder(mixText(c.mixOverflow), b -> {
            c.mixOverflow = !c.mixOverflow;
            b.setMessage(mixText(c.mixOverflow));
        }).bounds(left, y + step, 150, 20).build());

        this.addRenderableWidget(Button.builder(Lang.t("panel.options"), b -> {
            saveText();
            this.minecraft.setScreenAndShow(new OptionsScreen(this));
        }).bounds(right, y + step, 150, 20).build());

        this.includeBox = new EditBox(this.font, left, y + step * 3, 310, 20, Lang.t("panel.include"));
        this.includeBox.setMaxLength(500);
        this.includeBox.setHint(Component.literal("minecraft:stone, #minecraft:logs"));
        this.includeBox.setValue(c.include);
        this.addRenderableWidget(this.includeBox);

        this.excludeBox = new EditBox(this.font, left, y + step * 5, 310, 20, Lang.t("panel.exclude"));
        this.excludeBox.setMaxLength(500);
        this.excludeBox.setHint(Component.literal("minecraft:diamond, #minecraft:ores"));
        this.excludeBox.setValue(c.exclude);
        this.addRenderableWidget(this.excludeBox);

        this.addRenderableWidget(Button.builder(Lang.t("panel.start"), b -> {
            saveText();
            ChestToShulkerClient.sendRequest();
            onClose();
        }).bounds(left, this.height - 48, 150, 20).build());
        this.addRenderableWidget(Button.builder(Lang.t("panel.stop"), b -> {
            if (ClientPlayNetworking.canSend(CancelPayload.TYPE)) ClientPlayNetworking.send(new CancelPayload());
        }).bounds(right, this.height - 48, 150, 20).build());
        this.addRenderableWidget(Button.builder(Lang.t("gui.done"), b -> onClose())
                .bounds(this.width / 2 - 100, this.height - 24, 200, 20).build());
    }

    private void saveText() {
        ClientConfig c = ClientConfig.get();
        c.include = this.includeBox.getValue();
        c.exclude = this.excludeBox.getValue();
        ClientConfig.save();
    }

    private static Component modeName(GroupMode m) {
        return Lang.t("mode." + m.name().toLowerCase());
    }

    private static Component modeText(GroupMode m) {
        return Component.literal(Lang.s("panel.mode") + ": ").append(modeName(m)).append(" ▼");
    }

    private static Component mixText(boolean on) {
        return Component.literal(Lang.s("panel.spill") + ": " + Lang.s(on ? "gui.on" : "gui.off"));
    }

    /** Slider with a custom mapping between the 0..1 handle position and the real value. */
    private static class ConfigSlider extends AbstractSliderButton {
        private final String label;
        private final double step;
        private final java.util.function.DoubleUnaryOperator toValue;
        private final java.util.function.DoubleFunction<String> format;
        private final java.util.function.DoubleConsumer set;

        ConfigSlider(int x, int y, String label, double step, double current,
                     java.util.function.DoubleUnaryOperator toValue, java.util.function.DoubleUnaryOperator toPos,
                     java.util.function.DoubleFunction<String> format, java.util.function.DoubleConsumer set) {
            super(x, y, 150, 20, Component.empty(), Math.max(0, Math.min(1, toPos.applyAsDouble(current))));
            this.label = label;
            this.step = step;
            this.toValue = toValue;
            this.format = format;
            this.set = set;
            updateMessage();
        }

        private double real() {
            double raw = this.toValue.applyAsDouble(this.value);
            return Math.round(raw / this.step) * this.step;
        }

        @Override
        protected void updateMessage() {
            this.setMessage(Component.literal(this.label + ": " + this.format.apply(real())));
        }

        @Override
        protected void applyValue() {
            this.set.accept(real());
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        int left = this.width / 2 - 155;
        graphics.centeredText(this.font, this.title, this.width / 2, 12, 0xFFFFFFFF);
        graphics.text(this.font, Lang.t("panel.include"), left, 30 + 22 * 3 - 11, 0xFFAAAAAA);
        graphics.text(this.font, Lang.t("panel.exclude"), left, 30 + 22 * 5 - 11, 0xFFAAAAAA);
    }

    @Override
    public void onClose() {
        saveText();
        this.minecraft.setScreenAndShow(this.parent);
    }
}
