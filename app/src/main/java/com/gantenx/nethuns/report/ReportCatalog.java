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
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import com.gantenx.nethuns.backtest.BacktestJob;
import com.gantenx.nethuns.backtest.BacktestJobRepository;
import com.gantenx.nethuns.config.ReportProperties;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class ReportCatalog {

    private final ReportProperties properties;
    private final ReportRepository repository;
    private BacktestJobRepository jobs;

    public ReportCatalog(ReportProperties properties) {
        this(properties, null);
    }

    @Autowired
    public ReportCatalog(ReportProperties properties, ReportRepository repository) {
        this.properties = properties;
        this.repository = repository;
    }

    @Autowired(required = false)
    void setJobs(BacktestJobRepository jobs) {
        this.jobs = jobs;
    }

    /** Fills columns for reports stored before those columns existed. */
    @EventListener(ApplicationReadyEvent.class)
    public void backfillStrategies() {
        if (repository == null) {
            return;
        }
        syncFromDisk();
        for (ReportSummary report : repository.list()) {
            if (report.getStrategy() != null && report.getBuyHoldReturnPct() != null) {
                continue;
            }
            try {
                Map<String, Object> payload = repository.load(report.getId());
                fillStrategy(report, payload);
                report.setBuyHoldReturnPct(asDouble(asMap(payload.get("summary")).get("buyHoldReturnPct")));
                if (report.getStrategy() != null || report.getBuyHoldReturnPct() != null) {
                    repository.upsert(report, ReportJson.toJson(payload));
                }
            } catch (RuntimeException e) {
                log.warn("Skip backfilling strategy for report {}", report.getId(), e);
            }
        }
    }

    private void fillStrategy(ReportSummary report, Map<String, Object> payload) {
        report.setStrategy(asString(payload.get("strategy")));
        report.setPeriod(asString(payload.get("period")));
        report.setStrategyId(asString(asMap(payload.get("params")).get("strategyId")));
        if (report.getStrategy() != null || jobs == null) {
            return;
        }
        for (BacktestJob job : jobs.list()) {
            if (report.getId().equals(job.getReportId())) {
                report.setStrategy(job.getStrategy());
                report.setPeriod(job.getPeriod());
                try {
                    report.setStrategyId(asString(ReportJson.parse(job.getParamsJson()).get("strategyId")));
                } catch (RuntimeException ignored) {
                    // Older jobs may have no params.
                }
                return;
            }
        }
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
                Map<String, Object> payload = repository.load(id);
                ReportSummary stored = repository.find(id);
                if (stored != null) {
                    payload.put("strategyId", stored.getStrategyId());
                    if (payload.get("strategy") == null) {
                        payload.put("strategy", stored.getStrategy());
                    }
                    if (payload.get("period") == null) {
                        payload.put("period", stored.getPeriod());
                    }
                }
                return payload;
            } catch (ReportNotFoundException ignored) {
                // Fall through to files so a just-exported report is still readable.
            }
        }
        Path file = resolveFile(id);
        Map<String, Object> payload = readPayload(file);
        payload.put("strategyId", asString(asMap(payload.get("params")).get("strategyId")));
        return payload;
    }

    /** Removes the exported files first, otherwise the next disk sync would import the report again. */
    public synchronized void delete(String id) {
        String relative = stripExtension(ReportIds.decode(id));
        if (relative.startsWith("/") || relative.contains("..")) {
            throw new IllegalArgumentException("report id is invalid");
        }
        boolean found = repository != null && repository.find(id) != null;
        try {
            for (Path root : resolveRoots()) {
                for (String extension : new String[] {".json", ".html"}) {
                    Path file = root.resolve(relative + extension).normalize();
                    if (file.startsWith(root) && Files.isRegularFile(file)) {
                        Files.delete(file);
                        found = true;
                    }
                }
            }
        } catch (IOException e) {
            throw new IllegalStateException("failed to delete report files", e);
        }
        if (!found) {
            throw new ReportNotFoundException("report not found");
        }
        if (repository != null) {
            repository.delete(id);
        }
        if (jobs != null) {
            jobs.deleteByReportId(id);
        }
    }

    public synchronized void syncFromDisk() {
        if (repository == null) {
            return;
        }
        for (Map.Entry<String, ReportSummary> entry : scanFiles().entrySet()) {
            try {
                Path file = resolveExisting(entry.getValue().getRelativePath());
                Map<String, Object> payload = readPayload(file);
                fillStrategy(entry.getValue(), payload);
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
            summary.setStrategy(asString(payload.get("strategy")));
            summary.setPeriod(asString(payload.get("period")));
            summary.setStrategyId(asString(asMap(payload.get("params")).get("strategyId")));
            summary.setStartDate(asString(payload.get("startDate")));
            summary.setEndDate(asString(payload.get("endDate")));
            Map<String, Object> stats = asMap(payload.get("summary"));
            summary.setInitialBalance(asDouble(stats.get("initialBalance")));
            summary.setFinalBalance(asDouble(stats.get("finalBalance")));
            summary.setReturnPct(asDouble(stats.get("returnPct")));
            summary.setBuyHoldReturnPct(asDouble(stats.get("buyHoldReturnPct")));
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
