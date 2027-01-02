package com.gantenx.nethuns.indicator;

import com.gantenx.nethuns.model.IndicatorWriteRequest;
import com.gantenx.nethuns.model.SavedIndicator;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import com.gantenx.nethuns.persistence.IndicatorRepository;
import com.gantenx.nethuns.persistence.IndicatorRow;
import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import com.google.gson.Gson;

@Component
public class IndicatorCache {

    private static final Logger LOG = LoggerFactory.getLogger(IndicatorCache.class);
    private static final Gson GSON = new Gson();

    private final IndicatorRepository repository;
    private final Object lock = new Object();
    private final Cache<String, SavedIndicator> byId = CacheBuilder.newBuilder().build();
    private List<SavedIndicator> ordered = new ArrayList<SavedIndicator>();
    private long writeSeq;

    public IndicatorCache(IndicatorRepository repository) {
        this.repository = repository;
    }

    @PostConstruct
    public void load() {
        synchronized (lock) {
            replaceAll(listRows());
        }
    }

    @Scheduled(fixedDelay = 2000)
    public void sync() {
        synchronized (lock) {
            long seen = writeSeq;
            try {
                List<SavedIndicator> indicators = listRows();
                if (writeSeq != seen) {
                    return;
                }
                replaceAll(indicators);
            } catch (RuntimeException error) {
                LOG.warn("indicator cache sync failed", error);
            }
        }
    }

    public SavedIndicator find(String id) {
        if (id == null) {
            return null;
        }
        synchronized (lock) {
            SavedIndicator found = byId.getIfPresent(id);
            return found == null ? null : found.copy();
        }
    }

    public List<SavedIndicator> list() {
        synchronized (lock) {
            List<SavedIndicator> copy = new ArrayList<SavedIndicator>();
            for (SavedIndicator item : ordered) {
                copy.add(item.copy());
            }
            return copy;
        }
    }

    public void insert(SavedIndicator indicator) {
        synchronized (lock) {
            repository.insert(toRow(indicator));
            writeSeq++;
            replaceAll(listRows());
        }
    }

    public void update(SavedIndicator indicator) {
        synchronized (lock) {
            repository.update(toRow(indicator));
            writeSeq++;
            replaceAll(listRows());
        }
    }

    public void delete(String id) {
        synchronized (lock) {
            repository.delete(id);
            writeSeq++;
            replaceAll(listRows());
        }
    }

    private List<SavedIndicator> listRows() {
        List<SavedIndicator> indicators = new ArrayList<SavedIndicator>();
        for (IndicatorRow row : repository.list()) {
            indicators.add(toIndicator(row));
        }
        return indicators;
    }

    private void replaceAll(List<SavedIndicator> rows) {
        byId.invalidateAll();
        List<SavedIndicator> next = new ArrayList<SavedIndicator>();
        if (rows != null) {
            for (SavedIndicator row : rows) {
                if (row == null || row.getId() == null) {
                    continue;
                }
                SavedIndicator stored = row.copy();
                byId.put(stored.getId(), stored);
                next.add(stored);
            }
        }
        ordered = next;
    }

    private static IndicatorRow toRow(SavedIndicator indicator) {
        IndicatorRow row = new IndicatorRow();
        row.setId(indicator.getId());
        row.setName(indicator.getName());
        row.setKind(indicator.getKind());
        row.setSpecJson(GSON.toJson(indicator.toSpec()));
        row.setBuiltin(indicator.isBuiltin() ? 1 : 0);
        row.setCreatedAt(indicator.getCreatedAt());
        row.setUpdatedAt(indicator.getUpdatedAt());
        return row;
    }

    private static SavedIndicator toIndicator(IndicatorRow row) {
        if (row == null) {
            return null;
        }
        SavedIndicator indicator = new SavedIndicator();
        indicator.setId(row.getId());
        indicator.setName(row.getName());
        indicator.setKind(row.getKind());
        IndicatorWriteRequest spec = GSON.fromJson(row.getSpecJson(), IndicatorWriteRequest.class);
        if (spec != null) {
            indicator.setType(spec.getType());
            indicator.setSource(spec.getSource());
            indicator.setPeriod(spec.getPeriod());
            indicator.setFast(spec.getFast());
            indicator.setSlow(spec.getSlow());
            indicator.setSignal(spec.getSignal());
            indicator.setMultiplier(spec.getMultiplier());
            indicator.setLine(spec.getLine());
            indicator.setFormula(spec.getFormula());
            indicator.setInputs(spec.getInputs());
        }
        indicator.setBuiltin(row.getBuiltin() != 0);
        indicator.setCreatedAt(row.getCreatedAt());
        indicator.setUpdatedAt(row.getUpdatedAt());
        return indicator;
    }
}
