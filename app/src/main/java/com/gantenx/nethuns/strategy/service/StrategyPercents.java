package com.gantenx.nethuns.strategy.service;

import java.math.BigDecimal;
import com.gantenx.nethuns.commons.enums.Proportion;
import com.gantenx.nethuns.commons.utils.DecimalUtils;

public final class StrategyPercents {

    private static final BigDecimal ROUND_EPSILON = DecimalUtils.of("0.000000001");

    private StrategyPercents() {}

    public static BigDecimal sizeOrDefault(BigDecimal value, String label) {
        if (value == null) {
            return DecimalUtils.HUNDRED;
        }
        int rounded = value.setScale(0, DecimalUtils.ROUNDING).intValue();
        if (!DecimalUtils.near(value, DecimalUtils.of(rounded), ROUND_EPSILON) || rounded < 5 || rounded > 100 || rounded % 5 != 0) {
            throw new IllegalArgumentException(label + " must be a multiple of 5 between 5 and 100");
        }
        return DecimalUtils.of(rounded);
    }

    public static BigDecimal positiveOrNull(BigDecimal value) {
        if (value == null || DecimalUtils.le(value, DecimalUtils.ZERO)) {
            return null;
        }
        return value;
    }

    public static Proportion proportion(BigDecimal value) {
        return Proportion.fromValue(sizeOrDefault(value, "position percent").intValue());
    }
}
