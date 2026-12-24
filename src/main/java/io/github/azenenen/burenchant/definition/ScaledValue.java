package io.github.azenenen.burenchant.definition;

/**
 * A number that may depend on the enchantment level. Level 1 always equals {@code base}.
 * Results are kept inside {@code min} and {@code max}.
 */
public record ScaledValue(Mode mode, double base, double perLevel, double min, double max) {

    public enum Mode {
        /** {@code base} at every level. */
        FIXED,
        /** {@code base + perLevel * (level - 1)}. */
        LINEAR,
        /** {@code base * perLevel ^ (level - 1)}. */
        MULTIPLICATIVE
    }

    public ScaledValue {
        if (!Double.isFinite(base) || !Double.isFinite(perLevel) || Double.isNaN(min) || Double.isNaN(max)) {
            throw new IllegalArgumentException("numbers must be finite");
        }
        if (min > max) {
            throw new IllegalArgumentException("min must not be larger than max");
        }
    }

    public static ScaledValue fixed(double value) {
        return new ScaledValue(Mode.FIXED, value, 0, Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY);
    }

    public double at(int level) {
        double value = switch (mode) {
            case FIXED -> base;
            case LINEAR -> base + perLevel * (level - 1);
            case MULTIPLICATIVE -> base * Math.pow(perLevel, level - 1);
        };
        return Math.max(min, Math.min(max, value));
    }
}
