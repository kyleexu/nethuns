package com.gantenx.nethuns.engine.export;

import static com.gantenx.nethuns.commons.constant.Constants.joiner;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.engine.model.TradeRecord;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import lombok.extern.slf4j.Slf4j;

/**
 * 把回测结果写成静态 HTML 报告，并同时写出同名 JSON。
 */
@Slf4j
public class HtmlReportExporter {

    private static final Gson GSON = new GsonBuilder().serializeNulls().create();
    private static final String TEMPLATE_PATH = "html/backtest-report.html";

    private final String filePrefix;
    private final boolean exportEnabled;
    private Path lastHtmlPath;
    private Path lastJsonPath;
    private String lastRelativeId;

    public HtmlReportExporter() {
        this("trade_chart", true);
    }

    public HtmlReportExporter(String filePrefix, boolean exportEnabled) {
        this.filePrefix = filePrefix;
        this.exportEnabled = exportEnabled;
    }

    public String export(Symbol symbol, Map<Long, Candle> klineMap, TradeRecord tradeRecord,
            Map<String, Map<Long, Double>> indicators) {
        return export(symbol, klineMap, tradeRecord, indicators, null);
    }

    public String export(Symbol symbol, Map<Long, Candle> klineMap, TradeRecord tradeRecord,
            Map<String, Map<Long, Double>> indicators, Map<String, Object> meta) {
        return export(symbol, klineMap, tradeRecord, indicators, meta, generateUniqueId());
    }

    public String export(Symbol symbol, Map<Long, Candle> klineMap, TradeRecord tradeRecord,
            Map<String, Map<Long, Double>> indicators, Map<String, Object> meta, String fileId) {
        if (!exportEnabled) {
            log.debug("HTML report export is disabled, skipping");
            return null;
        }
        if (klineMap == null || klineMap.isEmpty()) {
            log.warn("K-line data is null or empty, skipping HTML report export");
            return null;
        }

        try {
            String fileName = String.format("%s_%s_%s", filePrefix, symbol.name(), fileId);
            Path filePath = Paths.get(reportPath(fileName));
            Files.createDirectories(filePath.getParent());
            String json = toJson(symbol, klineMap, tradeRecord, indicators, meta);
            Files.write(filePath, renderHtml(json).getBytes(StandardCharsets.UTF_8));
            Path jsonPath = siblingJson(filePath);
            Files.write(jsonPath, json.getBytes(StandardCharsets.UTF_8));
            this.lastHtmlPath = filePath;
            this.lastJsonPath = jsonPath;
            this.lastRelativeId = relativeId(filePath);
            log.info("HTML report exported: {}", filePath.toAbsolutePath());
            log.info("JSON report exported: {}", jsonPath.toAbsolutePath());
            return fileId;
        } catch (Exception e) {
            log.error("Failed to export HTML report for symbol {}", symbol, e);
            throw new HtmlReportExportException("Failed to export HTML report", e);
        }
    }

    String render(Symbol symbol, Map<Long, Candle> klineMap, TradeRecord tradeRecord,
            Map<String, Map<Long, Double>> indicators) throws IOException {
        return renderHtml(toJson(symbol, klineMap, tradeRecord, indicators, null));
    }

    String toJson(Symbol symbol, Map<Long, Candle> klineMap, TradeRecord tradeRecord,
            Map<String, Map<Long, Double>> indicators) {
        return toJson(symbol, klineMap, tradeRecord, indicators, null);
    }

    String toJson(Symbol symbol, Map<Long, Candle> klineMap, TradeRecord tradeRecord,
            Map<String, Map<Long, Double>> indicators, Map<String, Object> meta) {
        return GSON.toJson(ReportPayloadBuilder.build(symbol, klineMap, tradeRecord, indicators, meta)).replace("<",
                "\\u003c");
    }

    public Path getLastHtmlPath() {
        return lastHtmlPath;
    }

    public Path getLastJsonPath() {
        return lastJsonPath;
    }

    public String getLastRelativeId() {
        return lastRelativeId;
    }

    private String renderHtml(String json) throws IOException {
        return loadTemplate().replace("__REPORT_JSON__", json);
    }

    private String loadTemplate() throws IOException {
        InputStream stream = HtmlReportExporter.class.getClassLoader().getResourceAsStream(TEMPLATE_PATH);
        if (stream == null) {
            throw new IOException("HTML report template not found: " + TEMPLATE_PATH);
        }
        StringBuilder builder = new StringBuilder();
        try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            char[] buffer = new char[4096];
            int read;
            while ((read = reader.read(buffer)) >= 0) {
                builder.append(buffer, 0, read);
            }
        }
        return builder.toString();
    }

    private String reportPath(String fileName) {
        String timeWithoutDate = DateUtils.getDateTimeForExport(System.currentTimeMillis(), ZoneOffset.ofHours(8));
        return joiner.join(exportRoot(), timeWithoutDate, fileName + ".html");
    }

    static String exportRoot() {
        String configured = firstNonBlank(System.getProperty("nethuns.export-dir"), System.getenv("NETHUNS_EXPORT_DIR"));
        if (configured != null) {
            String first = configured.split(",")[0].trim();
            if (!first.isEmpty()) {
                return first;
            }
        }
        return "alpha/export";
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

    static Path siblingJson(Path htmlPath) {
        String name = htmlPath.getFileName().toString();
        String jsonName = name.endsWith(".html") ? name.substring(0, name.length() - 5) + ".json" : name + ".json";
        return htmlPath.resolveSibling(jsonName);
    }

    static String relativeId(Path htmlPath) {
        Path normalized = htmlPath.toAbsolutePath().normalize();
        Path root = Paths.get(exportRoot()).toAbsolutePath().normalize();
        String relative;
        if (normalized.startsWith(root)) {
            relative = root.relativize(normalized).toString().replace('\\', '/');
        } else {
            String path = normalized.toString().replace('\\', '/');
            int idx = path.lastIndexOf("/alpha/export/");
            relative = idx >= 0 ? path.substring(idx + "/alpha/export/".length()) : htmlPath.getFileName().toString();
        }
        if (relative.endsWith(".html")) {
            relative = relative.substring(0, relative.length() - 5);
        }
        return relative;
    }

    private String generateUniqueId() {
        return UUID.randomUUID().toString().substring(0, 16);
    }

    public static class HtmlReportExportException extends RuntimeException {
        public HtmlReportExportException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
