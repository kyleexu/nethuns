package com.gantenx.nethuns.job;

import java.math.BigDecimal;
import com.gantenx.nethuns.engine.executor.BrokerKind;
import com.gantenx.nethuns.engine.executor.TradeMode;
import lombok.Data;

/**
 * 三种模式共用的启动参数。
 */
@Data
public class JobStart {

    private TradeMode type;
    private String symbol;
    private String period;
    private String strategyId;
    private BigDecimal initialBalance;
    private String feeTemplateId;
    private String startDate;
    private String endDate;
    private Long pollSeconds;
    private BrokerKind brokerKind;

    public static JobStart backtest(JobStart request) {
        JobStart start = request == null ? new JobStart() : request;
        start.setType(TradeMode.BACKTEST);
        start.setBrokerKind(BrokerKind.MOCK);
        return start;
    }

    public static JobStart paper(JobStart request) {
        JobStart start = request == null ? new JobStart() : request;
        start.setType(TradeMode.PAPER);
        start.setBrokerKind(BrokerKind.MOCK);
        return start;
    }

    public static JobStart live(JobStart request) {
        JobStart start = request == null ? new JobStart() : request;
        start.setType(TradeMode.LIVE);
        return start;
    }
}
