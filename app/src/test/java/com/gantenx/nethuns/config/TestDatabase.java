package com.gantenx.nethuns.config;

public final class TestDatabase {

    private TestDatabase() {}

    public static ReportProperties properties() {
        ReportProperties properties = new ReportProperties();
        properties.getPostgres().setUrl(first(env("NETHUNS_DB_URL"), "jdbc:postgresql://127.0.0.1:5432/nethuns"));
        properties.getPostgres().setUsername(first(env("NETHUNS_DB_USER"), "nethuns"));
        properties.getPostgres().setPassword(env("NETHUNS_DB_PASSWORD"));
        return properties;
    }

    private static String env(String key) {
        String value = System.getenv(key);
        return value == null ? "" : value.trim();
    }

    private static String first(String value, String fallback) {
        return value == null || value.isEmpty() ? fallback : value;
    }
}
