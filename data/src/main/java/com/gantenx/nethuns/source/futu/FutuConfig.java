package com.gantenx.nethuns.source.futu;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import com.gantenx.nethuns.commons.constant.Constants;

/**
 * 读取 Futu OpenAPI 配置。优先环境变量，其次当前目录和上级目录的 .env。
 */
public final class FutuConfig {

    private static volatile boolean dotenvLoaded = false;

    private FutuConfig() {}

    public static String getHost() {
        String host = firstNonBlank(System.getenv("FUTU_HOST"), readDotenv("FUTU_HOST"), Constants.FUTU_URL);
        return host.endsWith("/") ? host.substring(0, host.length() - 1) : host;
    }

    public static String getAppKey() {
        return firstNonBlank(System.getenv("FUTU_APP_KEY"), readDotenv("FUTU_APP_KEY"));
    }

    public static Path getPrivateKeyFile() {
        String configured = firstNonBlank(System.getenv("FUTU_PRIVATE_KEY_FILE"), readDotenv("FUTU_PRIVATE_KEY_FILE"));
        if (configured != null) {
            return resolvePath(configured);
        }
        Path local = Paths.get("futu-private.pem");
        if (Files.isRegularFile(local)) {
            return local.toAbsolutePath();
        }
        return Paths.get("data-service", "futu-private.pem").toAbsolutePath();
    }

    public static int getAutype() {
        String raw = firstNonBlank(System.getenv("FUTU_AUTYPE"), readDotenv("FUTU_AUTYPE"), "0");
        try {
            int autype = Integer.parseInt(raw.trim());
            if (autype < 0 || autype > 2) {
                throw new IllegalArgumentException("FUTU_AUTYPE must be 0, 1 or 2");
            }
            return autype;
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("FUTU_AUTYPE must be 0, 1 or 2", e);
        }
    }

    public static void requireCredentials() {
        String appKey = getAppKey();
        Path keyFile = getPrivateKeyFile();
        if (appKey == null || appKey.isEmpty()) {
            throw new IllegalStateException("Missing FUTU_APP_KEY. Set it in the environment or .env file.");
        }
        if (!Files.isRegularFile(keyFile)) {
            throw new IllegalStateException("Missing Futu private key file: " + keyFile);
        }
    }

    private static Path resolvePath(String raw) {
        Path path = Paths.get(raw);
        if (path.isAbsolute()) {
            return path;
        }
        Path cwd = Paths.get("").toAbsolutePath().resolve(path).normalize();
        if (Files.isRegularFile(cwd)) {
            return cwd;
        }
        Path parent = Paths.get("").toAbsolutePath().getParent();
        if (parent != null) {
            Path fromParent = parent.resolve(path).normalize();
            if (Files.isRegularFile(fromParent)) {
                return fromParent;
            }
        }
        return cwd;
    }

    private static String readDotenv(String key) {
        loadDotenv();
        return DOTENV.get(key);
    }

    private static final java.util.Map<String, String> DOTENV = new java.util.LinkedHashMap<>();

    private static synchronized void loadDotenv() {
        if (dotenvLoaded) {
            return;
        }
        dotenvLoaded = true;
        loadDotenvFile(Paths.get(".env"));
        Path parent = Paths.get("").toAbsolutePath().getParent();
        if (parent != null) {
            loadDotenvFile(parent.resolve(".env"));
        }
    }

    private static void loadDotenvFile(Path path) {
        if (!Files.isRegularFile(path)) {
            return;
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
                if (!envKey.isEmpty() && !DOTENV.containsKey(envKey)) {
                    DOTENV.put(envKey, envVal);
                }
            }
        } catch (IOException ignored) {
            // Keep going with environment variables only.
        }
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
