package com.gantenx.nethuns.report;

import java.util.List;
import java.util.Map;

public interface ReportRepository {

    void upsert(ReportSummary summary, String payloadJson);

    List<ReportSummary> list();

    Map<String, Object> load(String id);

    ReportSummary find(String id);

    void delete(String id);
}
