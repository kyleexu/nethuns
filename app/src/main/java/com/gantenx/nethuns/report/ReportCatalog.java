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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import com.gantenx.nethuns.config.ReportProperties;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class ReportCatalog {

    private final ReportProperties properties;
    private final ReportRepository repository;

    public ReportCatalog(ReportProperties properties) {
        this(properties, null);
    }

    @Autowired
    public ReportCatalog(ReportProperties properties, ReportRepository repository) {
        this.properties = properties;
        this.repository = repository;
    }

    public List<ReportSummary> list() {
        syncFromDisk();
        if (repository != null) {
            return repository.list();
        }
        List<ReportSummary> reports = new ArrayList<ReportSummary>(scanFiles().values());
        Collections.sort(reports, new Comparator<ReportSummary>() {
            @Override
            public int compare(ReportSummary left, ReportSummary right) {
                return Long.compare(right.getModifiedAt(), left.getModifiedAt());
            }
        });
        return reports;
    }

    public Map<String, Object> load(String id) {
        syncFromDisk();
        if (repository != null) {
            try {
                return withoutRsi(repository.load(id));
            } catch (ReportNotFoundException ignored) {
                // Fall through to files so a just-exported report is still readable.
            }
        }
        Path file = resolveFile(id);
        return withoutRsi(readPayload(file));
    }

    public void syncFromDisk() {
        if (repository == null) {
            return;
        }
        for (Map.Entry<String, ReportSummary> entry : scanFiles().entrySet()) {
            try {
                Path file = resolveExisting(entry.getValue().getRelativePath());
                Map<String, Object> payload = readPayload(file);
                repository.upsert(entry.getValue(), ReportJson.toJson(payload));
            } catch (RuntimeException e) {
                log.warn("Skip importing report {}", entry.getKey(), e);
            }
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
        Path found = resolveExisting(relative);
        if (found != null) {
            return found;
        }
        throw new ReportNotFoundException("report not found");
    }

    private Path resolveExisting(String relative) {
        String normalized = relative;
        if (normalized.endsWith(".html") || normalized.endsWith(".json")) {
            normalized = normalized.substring(0, normalized.lastIndexOf('.'));
        }
        for (Path root : resolveRoots()) {
            Path json = root.resolve(normalized + ".json").normalize();
            if (json.startsWith(root) && Files.isRegularFile(json)) {
                return json;
            }
            Path html = root.resolve(normalized + ".html").normalize();
            if (html.startsWith(root) && Files.isRegularFile(html)) {
                return html;
            }
        }
        return null;
    }

    private Map<String, ReportSummary> scanFiles() {
        Map<String, ReportSummary> reports = new LinkedHashMap<String, ReportSummary>();
        Set<String> seen = new LinkedHashSet<String>();
        for (Path root : resolveRoots()) {
            collect(root, root, reports, seen);
        }
        return reports;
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

    private void collect(Path root, Path current, Map<String, ReportSummary> reports, Set<String> seen) {
        DirectoryStream<Path> stream = null;
        try {
            stream = Files.newDirectoryStream(current);
            for (Path child : stream) {
                if (Files.isDirectory(child)) {
                    collect(root, child, reports, seen);
                    continue;
                }
                if (!Files.isRegularFile(child)) {
                    continue;
                }
                String fileName = child.getFileName().toString();
                if (!fileName.endsWith(".html") && !fileName.endsWith(".json")) {
                    continue;
                }
                Path relative = root.relativize(child);
                String relativePath = relative.toString().replace('\\', '/');
                String withoutExt = stripExtension(relativePath);
                boolean jsonFile = fileName.endsWith(".json");
                if (seen.contains(withoutExt) && !jsonFile) {
                    continue;
                }
                seen.add(withoutExt);
                ReportSummary summary = toSummary(child, jsonFile ? withoutExt + ".json" : withoutExt + ".html");
                if (summary != null) {
                    reports.put(withoutExt, summary);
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
            Map<String, Object> payload = readPayload(file);
            ReportSummary summary = new ReportSummary();
            String withoutExt = stripExtension(relativePath);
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
            summary.setExportedAt(exportedAt(withoutExt, file));
            summary.setModifiedAt(Files.getLastModifiedTime(file).toMillis());
            return summary;
        } catch (Exception e) {
            log.warn("Skip unreadable report {}", file, e);
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> withoutRsi(Map<String, Object> payload) {
        if (payload == null) {
            return null;
        }
        Object indicators = payload.get("indicators");
        if (indicators instanceof List) {
            List<Object> kept = new ArrayList<Object>();
            for (Object item : (List<Object>) indicators) {
                if (!(item instanceof Map)) {
                    kept.add(item);
                    continue;
                }
                Object name = ((Map<String, Object>) item).get("name");
                if (name != null && "RSI".equalsIgnoreCase(String.valueOf(name))) {
                    continue;
                }
                kept.add(item);
            }
            payload.put("indicators", kept);
        }
        Object strategy = payload.get("strategy");
        if (strategy != null && "RSI".equalsIgnoreCase(String.valueOf(strategy))) {
            payload.remove("strategy");
        }
        payload.remove("params");
        return payload;
    }

    private Map<String, Object> readPayload(Path file) {
        try {
            String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
            if (file.getFileName().toString().endsWith(".json")) {
                return ReportJson.parse(text);
            }
            return ReportHtmlParser.parse(text);
        } catch (IOException e) {
            throw new ReportNotFoundException("failed to read report", e);
        } catch (IllegalArgumentException e) {
            throw new ReportNotFoundException("report payload is invalid", e);
        }
    }

    private static String stripExtension(String relativePath) {
        if (relativePath.endsWith(".html") || relativePath.endsWith(".json")) {
            return relativePath.substring(0, relativePath.length() - 5);
        }
        return relativePath;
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
