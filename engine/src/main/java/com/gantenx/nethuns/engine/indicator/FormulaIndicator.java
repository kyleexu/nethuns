package com.gantenx.nethuns.engine.indicator;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.indicator.base.AbstractIndicator;
import com.gantenx.nethuns.engine.indicator.base.Indicator;

/** Evaluates a numeric formula over already registered indicator series. */
public class FormulaIndicator extends AbstractIndicator<BigDecimal> {

    public interface Lookup {
        Indicator<BigDecimal> find(String name);
    }

    private final Node root;
    private final Lookup lookup;

    public FormulaIndicator(Map<Long, Candle> klineMap, String formula, Lookup lookup) {
        super(klineMap);
        if (formula == null || formula.trim().isEmpty()) {
            throw new IllegalArgumentException("formula is required");
        }
        this.lookup = lookup;
        this.root = new Parser(formula).parse();
        super.resultMap = this.calculate();
    }

    @Override
    protected Map<Long, BigDecimal> calculate() {
        Map<Long, BigDecimal> values = new LinkedHashMap<Long, BigDecimal>();
        List<Long> timestamps = getTimestamps();
        for (int i = 0; i < timestamps.size(); i++) {
            BigDecimal value = root.eval(timestamps, i);
            if (value != null) {
                values.put(timestamps.get(i), value);
            }
        }
        return values;
    }

    private interface Node {
        BigDecimal eval(List<Long> timestamps, int index);
    }

    private final class Parser {
        private final String text;
        private int pos;

        Parser(String text) {
            this.text = text;
        }

        Node parse() {
            Node node = expression();
            skip();
            if (pos != text.length()) {
                throw new IllegalArgumentException("invalid formula: " + text);
            }
            return node;
        }

        private Node expression() {
            Node left = term();
            while (true) {
                skip();
                if (match('+')) {
                    left = binary(left, term(), '+');
                } else if (match('-')) {
                    left = binary(left, term(), '-');
                } else {
                    return left;
                }
            }
        }

        private Node term() {
            Node left = factor();
            while (true) {
                skip();
                if (match('*')) {
                    left = binary(left, factor(), '*');
                } else if (match('/')) {
                    left = binary(left, factor(), '/');
                } else {
                    return left;
                }
            }
        }

        private Node factor() {
            skip();
            if (match('-')) {
                final Node inner = factor();
                return new Node() {
                    @Override
                    public BigDecimal eval(List<Long> timestamps, int index) {
                        BigDecimal value = inner.eval(timestamps, index);
                        return value == null ? null : DecimalUtils.negate(value);
                    }
                };
            }
            if (match('(')) {
                Node inner = expression();
                skip();
                if (!match(')')) {
                    throw new IllegalArgumentException("invalid formula: " + text);
                }
                return inner;
            }
            if (pos < text.length() && (Character.isDigit(text.charAt(pos)) || text.charAt(pos) == '.')) {
                return number();
            }
            String name = identifier();
            skip();
            if ("score".equals(name) && match('(')) {
                final Node inner = expression();
                skip();
                if (!match(',')) {
                    throw new IllegalArgumentException("score needs a window");
                }
                skip();
                final int window = window();
                skip();
                if (!match(')')) {
                    throw new IllegalArgumentException("invalid formula: " + text);
                }
                return score(inner, window);
            }
            return reference(name);
        }

        private Node number() {
            int start = pos;
            while (pos < text.length() && (Character.isDigit(text.charAt(pos)) || text.charAt(pos) == '.')) {
                pos++;
            }
            final BigDecimal value = DecimalUtils.of(text.substring(start, pos));
            return constant(value);
        }

        private int window() {
            int start = pos;
            while (pos < text.length() && Character.isDigit(text.charAt(pos))) {
                pos++;
            }
            if (start == pos) {
                throw new IllegalArgumentException("score window must be a whole number");
            }
            int window = Integer.parseInt(text.substring(start, pos));
            if (window < 2) {
                throw new IllegalArgumentException("score window must be >= 2");
            }
            return window;
        }

        private String identifier() {
            skip();
            int start = pos;
            if (pos >= text.length() || !Character.isLetter(text.charAt(pos))) {
                throw new IllegalArgumentException("invalid formula: " + text);
            }
            pos++;
            while (pos < text.length()) {
                char ch = text.charAt(pos);
                if (Character.isLetterOrDigit(ch) || ch == '_' || ch == '.') {
                    pos++;
                } else {
                    break;
                }
            }
            return text.substring(start, pos);
        }

        private void skip() {
            while (pos < text.length() && Character.isWhitespace(text.charAt(pos))) {
                pos++;
            }
        }

        private boolean match(char expected) {
            if (pos < text.length() && text.charAt(pos) == expected) {
                pos++;
                return true;
            }
            return false;
        }
    }

    private Node binary(final Node left, final Node right, final char op) {
        return new Node() {
            @Override
            public BigDecimal eval(List<Long> timestamps, int index) {
                BigDecimal a = left.eval(timestamps, index);
                BigDecimal b = right.eval(timestamps, index);
                if (a == null || b == null) {
                    return null;
                }
                if (op == '+') {
                    return DecimalUtils.add(a, b);
                }
                if (op == '-') {
                    return DecimalUtils.subtract(a, b);
                }
                if (op == '*') {
                    return DecimalUtils.multiply(a, b);
                }
                if (DecimalUtils.isZero(b)) {
                    return null;
                }
                return DecimalUtils.divide(a, b);
            }
        };
    }

    private Node constant(final BigDecimal value) {
        return new Node() {
            @Override
            public BigDecimal eval(List<Long> timestamps, int index) {
                return value;
            }
        };
    }

    private Node reference(final String name) {
        if (lookup.find(name) == null) {
            throw new IllegalArgumentException("unknown indicator: " + name);
        }
        return new Node() {
            @Override
            public BigDecimal eval(List<Long> timestamps, int index) {
                Indicator<BigDecimal> indicator = lookup.find(name);
                if (indicator == null) {
                    throw new IllegalArgumentException("unknown indicator: " + name);
                }
                return indicator.getValue(timestamps.get(index));
            }
        };
    }

    private Node score(final Node inner, final int window) {
        return new Node() {
            @Override
            public BigDecimal eval(List<Long> timestamps, int index) {
                if (index + 1 < window) {
                    return null;
                }
                BigDecimal current = inner.eval(timestamps, index);
                if (current == null) {
                    return null;
                }
                int counted = 0;
                int notAbove = 0;
                for (int i = index - window + 1; i <= index; i++) {
                    BigDecimal value = inner.eval(timestamps, i);
                    if (value == null) {
                        return null;
                    }
                    counted++;
                    if (DecimalUtils.le(value, current)) {
                        notAbove++;
                    }
                }
                return counted == 0 ? null : DecimalUtils.percent(DecimalUtils.of(notAbove), DecimalUtils.of(counted));
            }
        };
    }
}
