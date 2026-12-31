package com.gantenx.nethuns.report;

import java.util.List;
import java.util.Map;

public interface ReportRepository {

    void save(ReportSummary summary, String paramsJson, String payloadJson, List<Map<String, Object>> orders,
            List<Map<String, Object>> trades);

    List<ReportSummary> list();

    Map<String, Object> load(String id);

    ReportSummary find(String id);

    String payloadJson(String id);

    void delete(String id);
}
