package com.gantenx.nethuns.engine.executor;

import java.util.Collections;
import java.util.List;
import com.gantenx.nethuns.engine.model.TradeRecord;

/**
 * 仿真盘一次运行的结果。
 */
public class PaperResult {

    private final TradeRecord tradeRecord;
    private final List<PaperDecision> decisions;
    private final boolean liquidated;

    public PaperResult(TradeRecord tradeRecord, List<PaperDecision> decisions, boolean liquidated) {
        this.tradeRecord = tradeRecord;
        this.decisions = decisions == null ? Collections.emptyList() : Collections.unmodifiableList(decisions);
        this.liquidated = liquidated;
    }

    public TradeRecord getTradeRecord() {
        return tradeRecord;
    }

    public List<PaperDecision> getDecisions() {
        return decisions;
    }

    public boolean isLiquidated() {
        return liquidated;
    }
}
