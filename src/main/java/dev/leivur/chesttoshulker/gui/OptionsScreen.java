package dev.leivur.chesttoshulker.gui;

import dev.leivur.chesttoshulker.data.ClientConfig;
import dev.leivur.chesttoshulker.data.Lang;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Options screen, opened from Mod Menu or from the panel: language and result toast. */
public class OptionsScreen extends Screen {
    private final Screen parent;

    public OptionsScreen(Screen parent) {
        super(Component.literal("ChestToShulker options"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        ClientConfig c = ClientConfig.get();
        int left = this.width / 2 - 155;
        int right = this.width / 2 + 5;
        int y = 30;

        this.addRenderableWidget(Button.builder(languageText(c.language), b -> {
            List<DropdownScreen.Option<ClientConfig.Language>> options = new ArrayList<>();
            for (ClientConfig.Language l : ClientConfig.Language.values()) {
                options.add(new DropdownScreen.Option<>(languageName(l), l));
            }
            this.minecraft.setScreenAndShow(new DropdownScreen<>(this, left, y, 150, options, c.language, v -> {
                c.language = v;
                ClientConfig.save();
            }));
        }).bounds(left, y, 150, 20).build());

        this.addRenderableWidget(Button.builder(toastText(c.showToast), b -> {
            c.showToast = !c.showToast;
            b.setMessage(toastText(c.showToast));
        }).bounds(right, y, 150, 20).build());

        this.addRenderableWidget(Button.builder(Lang.t("gui.done"), b -> onClose())
                .bounds(this.width / 2 - 100, this.height - 24, 200, 20).build());
    }

    private static Component languageName(ClientConfig.Language l) {
        return switch (l) {
            case AUTO -> Lang.t("options.language_auto");
            case ENGLISH -> Component.literal("English");
            case SPANISH -> Component.literal("Español");
        };
    }

    private static Component languageText(ClientConfig.Language l) {
        return Component.literal(Lang.s("options.language") + ": ").append(languageName(l)).append(" ▼");
    }

    private static Component toastText(boolean on) {
        return Component.literal(Lang.s("options.toast") + ": " + Lang.s(on ? "gui.on" : "gui.off"));
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(this.font, Lang.t("options.title"), this.width / 2, 12, 0xFFFFFFFF);
    }

    @Override
    public void onClose() {
        ClientConfig.save();
        this.minecraft.setScreenAndShow(this.parent);
    }
}
