package com.gantenx.nethuns.engine.executor;

import java.util.Collections;
import java.util.List;
import com.gantenx.nethuns.engine.model.TradeRecord;

import lombok.Getter;

/**
 * 仿真盘一次运行的结果。
 */
@Getter
public class PaperResult {

    private final TradeRecord tradeRecord;
    private final List<ExecutionDecision> decisions;
    private final boolean liquidated;

    public PaperResult(TradeRecord tradeRecord, List<ExecutionDecision> decisions, boolean liquidated) {
        this.tradeRecord = tradeRecord;
        this.decisions = decisions == null ? Collections.emptyList() : Collections.unmodifiableList(decisions);
        this.liquidated = liquidated;
    }

}
