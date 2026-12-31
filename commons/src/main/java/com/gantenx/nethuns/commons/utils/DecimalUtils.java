package com.gantenx.nethuns.commons.utils;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

/** Exact decimal math for prices, quantities, money, and indicator values. */
public final class DecimalUtils {

    public static final BigDecimal ZERO = BigDecimal.ZERO;
    public static final BigDecimal ONE = BigDecimal.ONE;
    public static final BigDecimal TWO = new BigDecimal("2");
    public static final BigDecimal HUNDRED = new BigDecimal("100");
    public static final BigDecimal FIFTY = new BigDecimal("50");
    public static final BigDecimal EPSILON = new BigDecimal("0.000001");
    public static final int SCALE = 16;
    public static final RoundingMode ROUNDING = RoundingMode.HALF_UP;
    public static final MathContext CONTEXT = new MathContext(34, ROUNDING);

    private DecimalUtils() {}

    public static BigDecimal of(BigDecimal value) {
        return value;
    }

    public static BigDecimal of(long value) {
        return BigDecimal.valueOf(value);
    }

    public static BigDecimal of(int value) {
        return BigDecimal.valueOf(value);
    }

    public static BigDecimal of(String value) {
        if (value == null || value.trim().isEmpty()) {
            return null;
        }
        return new BigDecimal(value.trim());
    }

    public static BigDecimal of(Number value) {
        if (value == null) {
            return null;
        }
        if (value instanceof BigDecimal) {
            return (BigDecimal) value;
        }
        if (value instanceof Long || value instanceof Integer || value instanceof Short || value instanceof Byte) {
            return BigDecimal.valueOf(value.longValue());
        }
        return new BigDecimal(value.toString());
    }

    public static BigDecimal nz(BigDecimal value) {
        return value == null ? ZERO : value;
    }

    public static BigDecimal add(BigDecimal left, BigDecimal right) {
        return cap(nz(left).add(nz(right)));
    }

    public static BigDecimal subtract(BigDecimal left, BigDecimal right) {
        return cap(nz(left).subtract(nz(right)));
    }

    public static BigDecimal multiply(BigDecimal left, BigDecimal right) {
        return cap(nz(left).multiply(nz(right)));
    }

    public static BigDecimal divide(BigDecimal left, BigDecimal right) {
        if (right == null || right.compareTo(ZERO) == 0) {
            throw new ArithmeticException("Division by zero");
        }
        return nz(left).divide(right, SCALE, ROUNDING);
    }

    public static BigDecimal divide(BigDecimal left, int right) {
        return divide(left, of(right));
    }

    public static BigDecimal abs(BigDecimal value) {
        return nz(value).abs();
    }

    public static BigDecimal negate(BigDecimal value) {
        return nz(value).negate();
    }

    public static BigDecimal min(BigDecimal left, BigDecimal right) {
        return nz(left).min(nz(right));
    }

    public static BigDecimal max(BigDecimal left, BigDecimal right) {
        return nz(left).max(nz(right));
    }

    public static boolean eq(BigDecimal left, BigDecimal right) {
        return nz(left).compareTo(nz(right)) == 0;
    }

    public static boolean gt(BigDecimal left, BigDecimal right) {
        return nz(left).compareTo(nz(right)) > 0;
    }

    public static boolean ge(BigDecimal left, BigDecimal right) {
        return nz(left).compareTo(nz(right)) >= 0;
    }

    public static boolean lt(BigDecimal left, BigDecimal right) {
        return nz(left).compareTo(nz(right)) < 0;
    }

    public static boolean le(BigDecimal left, BigDecimal right) {
        return nz(left).compareTo(nz(right)) <= 0;
    }

    public static boolean isZero(BigDecimal value) {
        return eq(value, ZERO);
    }

    public static boolean isPositive(BigDecimal value) {
        return gt(value, ZERO);
    }

    public static boolean isNegative(BigDecimal value) {
        return lt(value, ZERO);
    }

    public static boolean near(BigDecimal left, BigDecimal right, BigDecimal epsilon) {
        return le(abs(subtract(left, right)), nz(epsilon));
    }

    public static BigDecimal percent(BigDecimal part, BigDecimal whole) {
        if (isZero(whole)) {
            return ZERO;
        }
        return multiply(divide(part, whole), HUNDRED);
    }

    public static BigDecimal sqrt(BigDecimal value) {
        if (value == null || isNegative(value)) {
            throw new ArithmeticException("Square root of a negative number");
        }
        if (isZero(value)) {
            return ZERO;
        }
        BigDecimal guess = value;
        BigDecimal two = TWO;
        for (int i = 0; i < 32; i++) {
            BigDecimal next = divide(add(guess, divide(value, guess)), two);
            if (near(next, guess, EPSILON)) {
                return next;
            }
            guess = next;
        }
        return guess;
    }

    public static String plain(BigDecimal value) {
        return value == null ? "" : value.stripTrailingZeros().toPlainString();
    }

    private static BigDecimal cap(BigDecimal value) {
        return value.scale() > SCALE ? value.setScale(SCALE, ROUNDING) : value;
    }
}
