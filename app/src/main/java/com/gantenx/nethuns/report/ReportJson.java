package com.gantenx.nethuns.report;

import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;

public final class ReportJson {

    private static final Gson GSON = new Gson();

    private ReportJson() {}

    public static String toJson(BacktestReport payload) {
        return GSON.toJson(payload);
    }

    public static BacktestReport parse(String json) {
        try {
            BacktestReport payload = GSON.fromJson(json, BacktestReport.class);
            if (payload == null) {
                throw new IllegalArgumentException("report payload is empty");
            }
            return payload;
        } catch (JsonSyntaxException e) {
            throw new IllegalArgumentException("report payload is not valid JSON", e);
        }
    }
}
