package com.gantenx.nethuns.strategy;

import com.gantenx.nethuns.commons.enums.Proportion;

public final class StrategyPercents {

    private StrategyPercents() {}

    public static double sizeOrDefault(Double value, String label) {
        if (value == null) {
            return 100.0;
        }
        int rounded = (int) Math.round(value);
        if (Math.abs(value - rounded) > 1e-9 || rounded < 5 || rounded > 100 || rounded % 5 != 0) {
            throw new IllegalArgumentException(label + " must be a multiple of 5 between 5 and 100");
        }
        return rounded;
    }

    public static Double positiveOrNull(Double value) {
        if (value == null || value <= 0) {
            return null;
        }
        return value;
    }

    public static Proportion proportion(Double value) {
        return Proportion.fromValue((int) Math.round(sizeOrDefault(value, "position percent")));
    }
}
