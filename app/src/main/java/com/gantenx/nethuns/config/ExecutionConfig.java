package com.gantenx.nethuns.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import com.gantenx.nethuns.execution.ExecutionSource;

/**
 * 读取 app 启动时的执行源。优先系统属性，其次环境变量和 .env。
 */
public final class ExecutionConfig {

    public static final String PROPERTY = "nethuns.execution";
    public static final String ENV = "NETHUNS_EXECUTION";

    private ExecutionConfig() {}

    public static ExecutionSource resolve(ExecutionSource fallback) {
        String raw = firstNonBlank(System.getProperty(PROPERTY), System.getenv(ENV), readDotenv(ENV));
        if (raw == null) {
            return fallback;
        }
        return ExecutionSource.from(raw);
    }

    public static ExecutionSource requireBarDriven(ExecutionSource fallback) {
        ExecutionSource source = resolve(fallback);
        if (!source.isBarDriven()) {
            throw new IllegalStateException("This run needs a bar-driven execution source, got " + source);
        }
        return source;
    }

    private static String readDotenv(String key) {
        Path parent = Paths.get("").toAbsolutePath().getParent();
        Path[] candidates = new Path[] {Paths.get(".env"), parent == null ? null : parent.resolve(".env")};
        for (Path path : candidates) {
            if (path == null || !Files.isRegularFile(path)) {
                continue;
            }
            try {
                for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
                    String trimmed = line.trim();
                    if (trimmed.isEmpty() || trimmed.startsWith("#") || !trimmed.contains("=")) {
                        continue;
                    }
                    int idx = trimmed.indexOf('=');
                    String envKey = trimmed.substring(0, idx).trim();
                    String envVal = trimmed.substring(idx + 1).trim();
                    if ((envVal.startsWith("\"") && envVal.endsWith("\""))
                            || (envVal.startsWith("'") && envVal.endsWith("'"))) {
                        envVal = envVal.substring(1, envVal.length() - 1);
                    }
                    if (key.equals(envKey) && !envVal.isEmpty()) {
                        return envVal;
                    }
                }
            } catch (IOException ignored) {
                // Fall through to the next candidate.
            }
        }
        return null;
    }

    private static String firstNonBlank(String... values) {
        if (values == null) {
            return null;
        }
        for (String value : values) {
            if (value != null && !value.trim().isEmpty()) {
                return value.trim();
            }
        }
        return null;
    }
}
