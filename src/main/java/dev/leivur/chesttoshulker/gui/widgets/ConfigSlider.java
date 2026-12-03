package dev.leivur.chesttoshulker.gui.widgets;

import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

import java.util.function.DoubleConsumer;
import java.util.function.DoubleFunction;
import java.util.function.DoubleUnaryOperator;

/** Slider with a custom mapping between the 0..1 handle position and the real value. */
public final class ConfigSlider extends AbstractSliderButton {
    private final String label;
    private final double step;
    private final DoubleUnaryOperator toValue;
    private final DoubleFunction<String> format;
    private final DoubleConsumer set;

    public ConfigSlider(int x, int y, int w, String label, double step, double current, DoubleUnaryOperator toValue,
                        DoubleUnaryOperator toPos, DoubleFunction<String> format, DoubleConsumer set) {
        super(x, y, w, 20, Component.empty(), Math.max(0, Math.min(1, toPos.applyAsDouble(current))));
        this.label = label;
        this.step = step;
        this.toValue = toValue;
        this.format = format;
        this.set = set;
        updateMessage();
    }

    private double real() {
        return Math.round(this.toValue.applyAsDouble(this.value) / this.step) * this.step;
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
