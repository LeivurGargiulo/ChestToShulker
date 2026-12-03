package dev.leivur.chesttoshulker.gui.widgets;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Consumer;

/**
 * A dropdown list drawn over its parent screen (the parent is rendered underneath, untouched). Pick with a click, or with
 * Up/Down + Enter; click elsewhere or press Escape to close. Modelled on OpenWaypoints' DropdownScreen.
 */
public final class Dropdown<T> extends Screen {
    public record Option<T>(Component label, T value) {}

    private static final int ROW = 16;
    private static final int PANEL = 0xFF101010, BORDER = 0xFFFFFFFF, HOVER = 0xFF404060, CURRENT = 0xFF2A2A2A, WHITE = 0xFFFFFFFF, GREY = 0xFF888888;

    private final Screen parent;
    private int x;
    private final int anchorY, anchorH;
    private int boxWidth;
    private final List<Option<T>> options;
    private final T selected;
    private final Consumer<T> onSelect;
    private int top, visibleRows, scroll, cursor;

    /** {@code (x, y, width)} describe the button that opened it; the list opens below it, or above when there is no room. */
    public Dropdown(Screen parent, int x, int y, int width, int height, List<Option<T>> options, T selected, Consumer<T> onSelect) {
        super(Component.empty());
        this.parent = parent;
        this.x = x;
        this.anchorY = y;
        this.anchorH = height;
        this.boxWidth = width;
        this.options = options;
        this.selected = selected;
        this.onSelect = onSelect;
        int at = 0;
        for (int i = 0; i < options.size(); i++) if (options.get(i).value().equals(selected)) at = i;
        this.cursor = at;
    }

    /** A button that shows "prefix value ▾" and opens a dropdown with the options. */
    public static <T> Button button(Screen owner, int x, int y, int w, int h, Component prefix, List<Option<T>> options, T selected, Consumer<T> onSelect) {
        Component current = options.stream().filter(o -> o.value().equals(selected)).map(Option::label).findFirst().orElse(Component.empty());
        Component text = Component.empty().append(prefix).append(current).append(" ▾");
        return Button.builder(text, b -> Minecraft.getInstance().setScreenAndShow(new Dropdown<>(owner, x, y, w, h, options, selected, onSelect)))
                .bounds(x, y, w, h).build();
    }

    @Override
    protected void init() {
        for (Option<T> o : options) boxWidth = Math.max(boxWidth, font.width(o.label()) + 16);
        x = Math.max(2, Math.min(x, width - boxWidth - 2));
        int maxRows = Math.max(1, (height - 8) / ROW);
        visibleRows = Math.min(options.size(), maxRows);
        int below = height - (anchorY + anchorH) - 4;
        if (visibleRows * ROW <= below) top = anchorY + anchorH;
        else if (visibleRows * ROW <= anchorY - 4) top = anchorY - visibleRows * ROW;
        else top = Math.max(4, height - 4 - visibleRows * ROW);
        reveal();
    }

    private void reveal() {
        if (cursor < scroll) scroll = cursor;
        else if (cursor >= scroll + visibleRows) scroll = cursor - visibleRows + 1;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, options.size() - visibleRows)));
    }

    private int indexAt(double mx, double my) {
        if (mx < x || mx >= x + boxWidth || my < top || my >= top + visibleRows * ROW) return -1;
        int i = scroll + (int) ((my - top) / ROW);
        return i < options.size() ? i : -1;
    }

    private void choose(int index) {
        // Apply first: showing the parent rebuilds its widgets from the state the callback changes.
        if (index >= 0 && index < options.size()) onSelect.accept(options.get(index).value());
        minecraft.setScreenAndShow(parent);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        // the parent draws its own background
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partial) {
        parent.extractRenderState(g, -1, -1, partial);
        g.fill(0, 0, width, height, 0x66000000);
        int h = visibleRows * ROW;
        g.fill(x - 1, top - 1, x + boxWidth + 1, top + h + 1, BORDER);
        g.fill(x, top, x + boxWidth, top + h, PANEL);
        int hover = indexAt(mouseX, mouseY);
        for (int row = 0; row < visibleRows; row++) {
            int i = scroll + row;
            if (i >= options.size()) break;
            int y = top + row * ROW;
            boolean current = options.get(i).value().equals(selected);
            if (i == hover || (hover < 0 && i == cursor)) g.fill(x, y, x + boxWidth, y + ROW, HOVER);
            else if (current) g.fill(x, y, x + boxWidth, y + ROW, CURRENT);
            g.text(font, options.get(i).label(), x + 4, y + 4, WHITE);
            if (current) g.text(font, "✔", x + boxWidth - 12 - (options.size() > visibleRows ? 4 : 0), y + 4, 0xFF55FF55);
        }
        if (options.size() > visibleRows) {
            int barH = Math.max(8, h * visibleRows / options.size());
            int barY = top + (int) ((h - barH) * (scroll / (double) (options.size() - visibleRows)));
            g.fill(x + boxWidth - 3, barY, x + boxWidth - 1, barY + barH, GREY);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) {
            choose(indexAt(event.x(), event.y())); // outside the list: just closes
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        scroll = Math.max(0, Math.min(Math.max(0, options.size() - visibleRows), scroll - (int) Math.signum(sy)));
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int k = event.input();
        if (k == InputConstants.KEY_DOWN || k == InputConstants.KEY_UP) {
            cursor = Math.max(0, Math.min(options.size() - 1, cursor + (k == InputConstants.KEY_DOWN ? 1 : -1)));
            reveal();
            return true;
        }
        if (k == InputConstants.KEY_RETURN || k == InputConstants.KEY_NUMPADENTER) {
            choose(cursor);
            return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        minecraft.setScreenAndShow(parent);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
