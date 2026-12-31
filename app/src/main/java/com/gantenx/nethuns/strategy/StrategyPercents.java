package com.gantenx.nethuns.strategy;

import java.math.BigDecimal;
import com.gantenx.nethuns.commons.enums.Proportion;
import com.gantenx.nethuns.commons.utils.Decimal;

public final class StrategyPercents {

    private static final BigDecimal ROUND_EPSILON = Decimal.of("0.000000001");

    private StrategyPercents() {}

    public static BigDecimal sizeOrDefault(BigDecimal value, String label) {
        if (value == null) {
            return Decimal.HUNDRED;
        }
        int rounded = value.setScale(0, Decimal.ROUNDING).intValue();
        if (!Decimal.near(value, Decimal.of(rounded), ROUND_EPSILON) || rounded < 5 || rounded > 100 || rounded % 5 != 0) {
            throw new IllegalArgumentException(label + " must be a multiple of 5 between 5 and 100");
        }
        return Decimal.of(rounded);
    }

    public static BigDecimal positiveOrNull(BigDecimal value) {
        if (value == null || Decimal.le(value, Decimal.ZERO)) {
            return null;
        }
        return value;
    }

    public static Proportion proportion(BigDecimal value) {
        return Proportion.fromValue(sizeOrDefault(value, "position percent").intValue());
    }
}
