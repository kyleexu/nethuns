package com.gantenx.nethuns.report;

import java.util.List;
import com.gantenx.nethuns.engine.model.ReportOrder;
import com.gantenx.nethuns.engine.model.ReportTrade;

public interface ReportRepository {

    void save(ReportSummary summary, String paramsJson, String payloadJson, List<ReportOrder> orders,
            List<ReportTrade> trades);

    List<ReportSummary> list();

    BacktestReport load(String id);

    ReportSummary find(String id);

    String payloadJson(String id);

    void delete(String id);
}
