package com.gantenx.nethuns.report;

import java.util.Map;
import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import com.google.gson.reflect.TypeToken;

public final class ReportJson {

    private static final Gson GSON = new Gson();
    private static final java.lang.reflect.Type MAP_TYPE = new TypeToken<Map<String, Object>>() {}.getType();

    private ReportJson() {}

    public static String toJson(Map<String, Object> payload) {
        return GSON.toJson(payload);
    }

    public static Map<String, Object> parse(String json) {
        try {
            Map<String, Object> payload = GSON.fromJson(json, MAP_TYPE);
            if (payload == null) {
                throw new IllegalArgumentException("report payload is empty");
            }
            return payload;
        } catch (JsonSyntaxException e) {
            throw new IllegalArgumentException("report payload is not valid JSON", e);
        }
    }
}
