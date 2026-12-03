package dev.leivur.chesttoshulker.gui;

/**
 * Pure layout maths for the mod's screens (no Minecraft types, unit-tested). One centered column that shrinks on
 * small GUI scales, split into two equal halves, with fixed-height rows.
 */
public final class UiLayout {
    public static final int MAX_WIDTH = 310;
    public static final int MIN_WIDTH = 150;
    public static final int MARGIN = 10;
    public static final int BUTTON_H = 20;
    public static final int GAP = 4;
    public static final int ROW = BUTTON_H + 2;

    private final int screenWidth;
    private final int screenHeight;

    public UiLayout(int screenWidth, int screenHeight) {
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;
    }

    /** Width of the content column. */
    public int width() {
        return Math.max(MIN_WIDTH, Math.min(MAX_WIDTH, screenWidth - 2 * MARGIN));
    }

    public int left() {
        return Math.max(0, (screenWidth - width()) / 2);
    }

    public int halfWidth() {
        return (width() - GAP) / 2;
    }

    public int rightX() {
        return left() + width() - halfWidth();
    }

    /** Top of the content: centered when it fits, otherwise pinned near the top. */
    public int top(int contentHeight) {
        return Math.max(6, Math.min(28, (screenHeight - contentHeight) / 2));
    }

    public int rowY(int top, int index) {
        return top + index * ROW;
    }
}
