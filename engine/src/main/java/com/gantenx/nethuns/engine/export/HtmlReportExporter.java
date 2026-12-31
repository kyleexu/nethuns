package com.gantenx.nethuns.engine.export;

import static com.gantenx.nethuns.commons.constant.Constants.joiner;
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
 * 把回测结果写成 JSON 报告，供前端报告页读取。
 */
@Slf4j
public class HtmlReportExporter {

    private static final Gson GSON = new GsonBuilder().serializeNulls().create();

    private final String filePrefix;
    private final boolean exportEnabled;
    private Path lastJsonPath;
    private String lastRelativeId;

    public HtmlReportExporter(String filePrefix, boolean exportEnabled) {
        this.filePrefix = filePrefix;
        this.exportEnabled = exportEnabled;
    }

    public String export(Symbol symbol, Map<Long, Candle> klineMap, TradeRecord tradeRecord,
            Map<String, Map<Long, Double>> indicators, Map<String, Object> meta) {
        return export(symbol, klineMap, tradeRecord, indicators, meta, generateUniqueId());
    }

    public String export(Symbol symbol, Map<Long, Candle> klineMap, TradeRecord tradeRecord,
            Map<String, Map<Long, Double>> indicators, Map<String, Object> meta, String fileId) {
        if (!exportEnabled) {
            log.debug("Report export is disabled, skipping");
            return null;
        }
        if (klineMap == null || klineMap.isEmpty()) {
            log.warn("K-line data is null or empty, skipping report export");
            return null;
        }

        try {
            String fileName = String.format("%s_%s_%s", filePrefix, symbol.name(), fileId);
            Path jsonPath = Paths.get(reportPath(fileName));
            Files.createDirectories(jsonPath.getParent());
            String json = toJson(symbol, klineMap, tradeRecord, indicators, meta);
            Files.write(jsonPath, json.getBytes(StandardCharsets.UTF_8));
            this.lastJsonPath = jsonPath;
            this.lastRelativeId = relativeId(jsonPath);
            log.info("JSON report exported: {}", jsonPath.toAbsolutePath());
            return fileId;
        } catch (Exception e) {
            log.error("Failed to export report for symbol {}", symbol, e);
            throw new HtmlReportExportException("Failed to export report", e);
        }
    }

    String toJson(Symbol symbol, Map<Long, Candle> klineMap, TradeRecord tradeRecord,
            Map<String, Map<Long, Double>> indicators, Map<String, Object> meta) {
        return GSON.toJson(ReportPayloadBuilder.build(symbol, klineMap, tradeRecord, indicators, meta)).replace("<",
                "\\u003c");
    }

    public Path getLastJsonPath() {
        return lastJsonPath;
    }

    public String getLastRelativeId() {
        return lastRelativeId;
    }

    private String reportPath(String fileName) {
        String timeWithoutDate = DateUtils.getDateTimeForExport(System.currentTimeMillis(), ZoneOffset.ofHours(8));
        return joiner.join(exportRoot(), timeWithoutDate, fileName + ".json");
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

    static String relativeId(Path reportPath) {
        Path normalized = reportPath.toAbsolutePath().normalize();
        Path root = Paths.get(exportRoot()).toAbsolutePath().normalize();
        String relative;
        if (normalized.startsWith(root)) {
            relative = root.relativize(normalized).toString().replace('\\', '/');
        } else {
            String path = normalized.toString().replace('\\', '/');
            int idx = path.lastIndexOf("/alpha/export/");
            relative = idx >= 0 ? path.substring(idx + "/alpha/export/".length()) : reportPath.getFileName().toString();
        }
        if (relative.endsWith(".html") || relative.endsWith(".json")) {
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
