package com.gantenx.nethuns.report;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import com.gantenx.nethuns.config.ReportProperties;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class ReportCatalog {

    private final ReportProperties properties;

    public ReportCatalog(ReportProperties properties) {
        this.properties = properties;
    }

    public List<ReportSummary> list() {
        List<ReportSummary> reports = new ArrayList<ReportSummary>();
        Set<String> seen = new LinkedHashSet<String>();
        for (Path root : resolveRoots()) {
            collect(root, root, reports, seen);
        }
        Collections.sort(reports, new Comparator<ReportSummary>() {
            @Override
            public int compare(ReportSummary left, ReportSummary right) {
                return Long.compare(right.getModifiedAt(), left.getModifiedAt());
            }
        });
        return reports;
    }

    public Map<String, Object> load(String id) {
        Path file = resolveFile(id);
        try {
            String html = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
            return ReportHtmlParser.parse(html);
        } catch (IOException e) {
            throw new ReportNotFoundException("failed to read report", e);
        } catch (IllegalArgumentException e) {
            throw new ReportNotFoundException("report payload is invalid", e);
        }
    }

    List<Path> resolveRoots() {
        List<Path> roots = new ArrayList<Path>();
        Set<String> seen = new LinkedHashSet<String>();
        String configured = properties == null ? null : properties.getExportDir();
        if (configured != null && !configured.trim().isEmpty()) {
            String[] parts = configured.split(",");
            for (int i = 0; i < parts.length; i++) {
                addRoot(roots, seen, Paths.get(parts[i].trim()));
            }
            return roots;
        }
        Path cwd = Paths.get("").toAbsolutePath().normalize();
        addRoot(roots, seen, cwd.resolve("alpha/export"));
        addRoot(roots, seen, cwd.resolve("app/alpha/export"));
        Path parent = cwd.getParent();
        if (parent != null) {
            addRoot(roots, seen, parent.resolve("alpha/export"));
            addRoot(roots, seen, parent.resolve("app/alpha/export"));
        }
        return roots;
    }

    Path resolveFile(String id) {
        String relative = ReportIds.decode(id);
        if (relative.startsWith("/") || relative.contains("..")) {
            throw new IllegalArgumentException("report id is invalid");
        }
        if (!relative.endsWith(".html")) {
            relative = relative + ".html";
        }
        for (Path root : resolveRoots()) {
            Path resolved = root.resolve(relative).normalize();
            if (!resolved.startsWith(root)) {
                continue;
            }
            if (Files.isRegularFile(resolved)) {
                return resolved;
            }
        }
        throw new ReportNotFoundException("report not found");
    }

    private void addRoot(List<Path> roots, Set<String> seen, Path candidate) {
        if (candidate == null) {
            return;
        }
        Path normalized = candidate.toAbsolutePath().normalize();
        if (!Files.isDirectory(normalized)) {
            return;
        }
        String key = normalized.toString();
        if (seen.add(key)) {
            roots.add(normalized);
        }
    }

    private void collect(Path root, Path current, List<ReportSummary> reports, Set<String> seen) {
        DirectoryStream<Path> stream = null;
        try {
            stream = Files.newDirectoryStream(current);
            for (Path child : stream) {
                if (Files.isDirectory(child)) {
                    collect(root, child, reports, seen);
                    continue;
                }
                if (!Files.isRegularFile(child) || !child.getFileName().toString().endsWith(".html")) {
                    continue;
                }
                Path relative = root.relativize(child);
                String relativePath = relative.toString().replace('\\', '/');
                if (!seen.add(relativePath)) {
                    continue;
                }
                ReportSummary summary = toSummary(child, relativePath);
                if (summary != null) {
                    reports.add(summary);
                }
            }
        } catch (IOException e) {
            log.warn("Failed to scan report directory {}", current, e);
        } finally {
            if (stream != null) {
                try {
                    stream.close();
                } catch (IOException ignored) {
                    // ignore
                }
            }
        }
    }

    private ReportSummary toSummary(Path file, String relativePath) {
        try {
            String html = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
            Map<String, Object> payload = ReportHtmlParser.parse(html);
            ReportSummary summary = new ReportSummary();
            String withoutExt = relativePath.endsWith(".html")
                    ? relativePath.substring(0, relativePath.length() - 5)
                    : relativePath;
            summary.setId(ReportIds.encode(withoutExt));
            summary.setFileName(file.getFileName().toString());
            summary.setRelativePath(relativePath);
            summary.setSymbol(asString(payload.get("symbol")));
            summary.setStartDate(asString(payload.get("startDate")));
            summary.setEndDate(asString(payload.get("endDate")));
            Map<String, Object> stats = asMap(payload.get("summary"));
            summary.setInitialBalance(asDouble(stats.get("initialBalance")));
            summary.setFinalBalance(asDouble(stats.get("finalBalance")));
            summary.setReturnPct(asDouble(stats.get("returnPct")));
            summary.setTradeCount(asInt(stats.get("tradeCount")));
            summary.setOrderCount(asInt(stats.get("orderCount")));
            summary.setExportedAt(exportedAt(relativePath, file));
            summary.setModifiedAt(Files.getLastModifiedTime(file).toMillis());
            return summary;
        } catch (Exception e) {
            log.warn("Skip unreadable report {}", file, e);
            return null;
        }
    }

    private static String exportedAt(String relativePath, Path file) throws IOException {
        String[] parts = relativePath.split("/");
        if (parts.length >= 3) {
            return parts[0] + " " + parts[1];
        }
        return String.valueOf(Files.getLastModifiedTime(file).toMillis());
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object value) {
        if (value instanceof Map) {
            return (Map<String, Object>) value;
        }
        return Collections.emptyMap();
    }

    private static String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static Double asDouble(Object value) {
        if (value instanceof Number) {
            return ((Number) value).doubleValue();
        }
        return null;
    }

    private static Integer asInt(Object value) {
        if (value instanceof Number) {
            return ((Number) value).intValue();
        }
        return null;
    }
}
