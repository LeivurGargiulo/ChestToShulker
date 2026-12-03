package dev.leivur.chesttoshulker.gui;

import dev.leivur.chesttoshulker.ChestToShulkerClient;
import dev.leivur.chesttoshulker.data.ClientConfig;
import dev.leivur.chesttoshulker.data.Lang;
import dev.leivur.chesttoshulker.filter.FilterCheck;
import dev.leivur.chesttoshulker.group.GroupMode;
import dev.leivur.chesttoshulker.gui.widgets.ConfigSlider;
import dev.leivur.chesttoshulker.gui.widgets.Dropdown;
import dev.leivur.chesttoshulker.gui.widgets.Widgets;
import dev.leivur.chesttoshulker.net.CancelPayload;
import dev.leivur.chesttoshulker.net.ProgressPayload;
import dev.leivur.chesttoshulker.net.RequestPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

/**
 * Panel opened from the inventory button: mode, radius, spill, item filters, start and stop. Filters are checked as you
 * type, and the status line shows the problem, the live progress, or that it is ready.
 */
public class OrganizeScreen extends Screen {
    private static final int TITLE_H = 14;
    private static final int LABEL_H = 11;

    private final Screen parent;
    private UiLayout layout;
    private EditBox includeBox;
    private EditBox excludeBox;
    private Button startButton;
    private Button stopButton;
    private List<FilterCheck.Problem> includeProblems = List.of();
    private List<FilterCheck.Problem> excludeProblems = List.of();

    // y positions computed in init() so rendering and widgets always agree
    private int top;
    private int whatLabelY;
    private int filtersLabelY;
    private int includeLabelY;
    private int excludeLabelY;
    private int statusY;

    public OrganizeScreen(Screen parent) {
        super(Lang.t("panel.title"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        ClientConfig c = ClientConfig.get();
        layout = new UiLayout(this.width, this.height);
        int left = layout.left();
        int right = layout.rightX();
        int half = layout.halfWidth();
        int full = layout.width();

        top = layout.top(250);
        int y = top + TITLE_H;
        whatLabelY = y;
        y += LABEL_H;

        List<Dropdown.Option<GroupMode>> modes = new ArrayList<>();
        for (GroupMode m : GroupMode.values()) modes.add(new Dropdown.Option<>(modeName(m), m));
        Button mode = Dropdown.button(this, left, y, half, 20, Component.literal(Lang.s("panel.mode") + ": "), modes, c.mode, v -> {
            c.mode = v;
            ClientConfig.save();
        });
        mode.setTooltip(Tooltip.create(Lang.t("panel.mode_tip")));
        this.addRenderableWidget(mode);

        ConfigSlider radius = new ConfigSlider(right, y, half, Lang.s("panel.radius"), 1, c.radius,
                t -> 1 + t * 47, v -> (v - 1) / 47, v -> Lang.s("panel.blocks", (int) v), v -> c.radius = (int) v);
        radius.setTooltip(Tooltip.create(Lang.t("panel.radius_tip")));
        this.addRenderableWidget(radius);
        y += UiLayout.ROW;

        this.addRenderableWidget(Widgets.toggle(left, y, half, "panel.spill", "panel.spill_tip",
                () -> c.mixOverflow, v -> c.mixOverflow = v));
        this.addRenderableWidget(Widgets.plain(right, y, half, Lang.t("panel.options"), Lang.t("panel.options_tip"), b -> {
            saveText();
            this.minecraft.setScreenAndShow(new OptionsScreen(this));
        }));
        y += UiLayout.ROW + 4;

        filtersLabelY = y;
        y += LABEL_H;
        includeLabelY = y;
        y += LABEL_H;
        includeBox = filterBox(left, y, full, "panel.include", "panel.include_tip", "minecraft:stone, #minecraft:logs",
                c.include, p -> includeProblems = p);
        y += UiLayout.ROW + 2;
        excludeLabelY = y;
        y += LABEL_H;
        excludeBox = filterBox(left, y, full, "panel.exclude", "panel.exclude_tip", "minecraft:diamond, #minecraft:ores",
                c.exclude, p -> excludeProblems = p);
        y += UiLayout.ROW + 4;

        statusY = y;
        y += 14;

        startButton = this.addRenderableWidget(Widgets.plain(left, y, half, Lang.t("panel.start"), Lang.t("panel.start_tip"), b -> {
            saveText();
            ChestToShulkerClient.sendRequest();
            onClose();
        }));
        stopButton = this.addRenderableWidget(Widgets.plain(right, y, half, Lang.t("panel.stop"), Lang.t("panel.stop_tip"), b -> {
            if (ClientPlayNetworking.canSend(CancelPayload.TYPE)) ClientPlayNetworking.send(new CancelPayload());
        }));
        y += UiLayout.ROW;
        this.addRenderableWidget(Widgets.plain(left, y, full, Lang.t("gui.done"), null, b -> onClose()));
    }

    private EditBox filterBox(int x, int y, int w, String labelKey, String tipKey, String hint, String value,
                              java.util.function.Consumer<List<FilterCheck.Problem>> problems) {
        EditBox box = new EditBox(this.font, x, y, w, 20, Lang.t(labelKey));
        box.setMaxLength(500);
        box.setHint(Component.literal(hint));
        box.setTooltip(Tooltip.create(Lang.t(tipKey)));
        box.setResponder(text -> {
            List<FilterCheck.Problem> found = FilterCheck.check(text, OrganizeScreen::itemExists);
            problems.accept(found);
            box.setTextColor(found.isEmpty() ? 0xFFE0E0E0 : Widgets.RED);
        });
        box.setValue(value); // fires the responder, which sets the problems and the color for the saved text
        return this.addRenderableWidget(box);
    }

    private static boolean itemExists(String id) {
        Identifier parsed = Identifier.tryParse(id);
        return parsed != null && BuiltInRegistries.ITEM.containsKey(parsed);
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

    private boolean serverHasMod() {
        return ClientPlayNetworking.canSend(RequestPayload.TYPE);
    }

    private boolean running() {
        ProgressPayload p = ChestToShulkerClient.lastProgress;
        return p != null && p.state() < ProgressPayload.DONE;
    }

    /** Text and color of the status line, by priority: no server, bad filter, run in progress, ready. */
    private Component status(int[] color) {
        color[0] = Widgets.RED;
        if (!serverHasMod()) return Lang.t("panel.no_server");
        color[0] = Widgets.YELLOW;
        FilterCheck.Problem p = !includeProblems.isEmpty() ? includeProblems.get(0)
                : !excludeProblems.isEmpty() ? excludeProblems.get(0) : null;
        if (p != null) return Lang.t("panel.filter_problem", p.entry(), Lang.s("panel.problem_" + p.reason()));
        color[0] = Widgets.GREY;
        if (running()) {
            ProgressPayload prog = ChestToShulkerClient.lastProgress;
            return Lang.t("panel.running", prog.itemsMoved(), prog.containersLeft());
        }
        return Lang.t("panel.ready");
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        boolean ok = serverHasMod() && includeProblems.isEmpty() && excludeProblems.isEmpty();
        startButton.active = ok && !running();
        stopButton.active = serverHasMod() && running();
        super.extractRenderState(graphics, mouseX, mouseY, partialTick);

        int left = layout.left();
        graphics.centeredText(this.font, this.title, this.width / 2, top, Widgets.WHITE);
        graphics.text(this.font, Lang.t("panel.section_what"), left, whatLabelY, Widgets.GREY);
        graphics.text(this.font, Lang.t("panel.section_filters"), left, filtersLabelY, Widgets.GREY);
        graphics.text(this.font, Lang.t("panel.include"), left, includeLabelY, Widgets.WHITE);
        graphics.text(this.font, Lang.t("panel.exclude"), left, excludeLabelY, Widgets.WHITE);
        int[] color = new int[1];
        graphics.text(this.font, status(color), left, statusY, color[0]);
    }

    @Override
    public void onClose() {
        saveText();
        this.minecraft.setScreenAndShow(this.parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
