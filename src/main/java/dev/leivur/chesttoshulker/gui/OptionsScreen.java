package dev.leivur.chesttoshulker.gui;

import dev.leivur.chesttoshulker.data.ClientConfig;
import dev.leivur.chesttoshulker.data.Lang;
import dev.leivur.chesttoshulker.gui.widgets.Dropdown;
import dev.leivur.chesttoshulker.gui.widgets.Widgets;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

/** Options screen, opened from Mod Menu or from the panel: language and result pop-up. */
public class OptionsScreen extends Screen {
    private final Screen parent;
    private UiLayout layout;
    private int top;

    public OptionsScreen(Screen parent) {
        super(Lang.t("options.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        ClientConfig c = ClientConfig.get();
        layout = new UiLayout(this.width, this.height);
        top = layout.top(110);
        int y = layout.rowY(top, 1);

        List<Dropdown.Option<ClientConfig.Language>> languages = new ArrayList<>();
        for (ClientConfig.Language l : ClientConfig.Language.values()) languages.add(new Dropdown.Option<>(languageName(l), l));
        Button language = Dropdown.button(this, layout.left(), y, layout.halfWidth(), 20,
                Component.literal(Lang.s("options.language") + ": "), languages, c.language, v -> {
                    c.language = v;
                    ClientConfig.save();
                });
        language.setTooltip(Tooltip.create(Lang.t("options.language_tip")));
        this.addRenderableWidget(language);

        this.addRenderableWidget(Widgets.toggle(layout.rightX(), y, layout.halfWidth(), "options.toast", "options.toast_tip",
                () -> c.showToast, v -> c.showToast = v));

        this.addRenderableWidget(Widgets.plain(layout.left(), layout.rowY(top, 3), layout.width(), Lang.t("gui.done"), null,
                b -> onClose()));
    }

    private static Component languageName(ClientConfig.Language l) {
        return switch (l) {
            case AUTO -> Lang.t("options.language_auto");
            case ENGLISH -> Component.literal("English");
            case SPANISH -> Component.literal("Español");
        };
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);
        graphics.centeredText(this.font, this.title, this.width / 2, top, Widgets.WHITE);
    }

    @Override
    public void onClose() {
        ClientConfig.save();
        this.minecraft.setScreenAndShow(this.parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
