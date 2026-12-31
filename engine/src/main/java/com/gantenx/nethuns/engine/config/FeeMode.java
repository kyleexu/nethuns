package com.gantenx.nethuns.engine.config;

public enum FeeMode {
    RATE,
    FIXED;

    public static FeeMode from(String raw) {
        if (raw == null || raw.trim().isEmpty()) {
            return RATE;
        }
        String value = raw.trim().toUpperCase();
        if ("FIXED".equals(value) || "PER_TRADE".equals(value)) {
            return FIXED;
        }
        if ("RATE".equals(value) || "PERCENT".equals(value) || "RATIO".equals(value)) {
            return RATE;
        }
        throw new IllegalArgumentException("unsupported fee mode: " + raw);
    }
}
