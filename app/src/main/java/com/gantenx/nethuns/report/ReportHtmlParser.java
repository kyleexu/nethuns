package com.gantenx.nethuns.report;

import java.util.Map;
import com.google.gson.Gson;
import com.google.gson.JsonSyntaxException;
import com.google.gson.reflect.TypeToken;

/**
 * 从静态 HTML 回测报告中抽出嵌入的 REPORT JSON。
 */
public final class ReportHtmlParser {

    private static final String MARKER = "const REPORT = ";
    private static final Gson GSON = new Gson();
    private static final java.lang.reflect.Type MAP_TYPE = new TypeToken<Map<String, Object>>() {}.getType();

    private ReportHtmlParser() {}

    public static String extractJson(String html) {
        if (html == null) {
            throw new IllegalArgumentException("report html is empty");
        }
        int marker = html.indexOf(MARKER);
        if (marker < 0) {
            throw new IllegalArgumentException("REPORT payload not found");
        }
        int start = marker + MARKER.length();
        while (start < html.length() && Character.isWhitespace(html.charAt(start))) {
            start++;
        }
        if (start >= html.length() || html.charAt(start) != '{') {
            throw new IllegalArgumentException("REPORT payload is not a JSON object");
        }
        int end = findObjectEnd(html, start);
        return html.substring(start, end + 1);
    }

    @SuppressWarnings("unchecked")
    public static Map<String, Object> parse(String html) {
        String json = extractJson(html);
        try {
            Map<String, Object> payload = GSON.fromJson(json, MAP_TYPE);
            if (payload == null) {
                throw new IllegalArgumentException("REPORT payload is empty");
            }
            return payload;
        } catch (JsonSyntaxException e) {
            throw new IllegalArgumentException("REPORT payload is not valid JSON", e);
        }
    }

    private static int findObjectEnd(String html, int start) {
        int depth = 0;
        boolean inString = false;
        boolean escaped = false;
        for (int i = start; i < html.length(); i++) {
            char ch = html.charAt(i);
            if (inString) {
                if (escaped) {
                    escaped = false;
                } else if (ch == '\\') {
                    escaped = true;
                } else if (ch == '"') {
                    inString = false;
                }
                continue;
            }
            if (ch == '"') {
                inString = true;
            } else if (ch == '{') {
                depth++;
            } else if (ch == '}') {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        throw new IllegalArgumentException("REPORT payload is truncated");
    }
}
