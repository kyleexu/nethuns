package com.gantenx.nethuns.report;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * 报告 id 使用相对路径的 URL-safe Base64，避免路径里的斜杠被 Tomcat 拒绝。
 */
public final class ReportIds {

    private ReportIds() {}

    public static String encode(String relativePath) {
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(relativePath.getBytes(StandardCharsets.UTF_8));
    }

    public static String decode(String id) {
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException("report id is empty");
        }
        try {
            byte[] decoded = Base64.getUrlDecoder().decode(id);
            String path = new String(decoded, StandardCharsets.UTF_8).trim();
            if (path.isEmpty()) {
                throw new IllegalArgumentException("report id is empty");
            }
            return path.replace('\\', '/');
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("report id is invalid", e);
        }
    }
}
