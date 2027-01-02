package com.gantenx.nethuns.job;

import java.util.List;
import java.util.UUID;

import com.gantenx.nethuns.model.job.Job;
import com.gantenx.nethuns.model.job.JobStart;
import org.springframework.stereotype.Service;
import com.gantenx.nethuns.strategy.model.StrategyRun;
import com.gantenx.nethuns.strategy.model.CompiledStrategy;
import com.gantenx.nethuns.commons.enums.JobStatus;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.commons.enums.FeeMode;
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.commons.enums.BrokerKind;
import com.gantenx.nethuns.engine.executor.TradeEvent;
import com.gantenx.nethuns.engine.executor.TradeEventProxy;
import com.gantenx.nethuns.commons.enums.TradeMode;
import com.gantenx.nethuns.engine.executor.TradeNew;
import com.gantenx.nethuns.model.fee.FeeTemplate;
import com.gantenx.nethuns.fee.FeeTemplateService;
import com.gantenx.nethuns.strategy.service.StrategyService;
import com.gantenx.nethuns.model.symbol.ListedSymbol;
import com.gantenx.nethuns.symbol.SymbolCatalog;

/**
 * 回测、仿真、实盘共用的启动与创建。
 */
@Service
public class JobStarter {

    public static final long DEFAULT_POLL_SECONDS = 60L;

    private final SymbolCatalog symbols;
    private final StrategyService strategies;
    private final FeeTemplateService fees;
    private final TradeEventProxy proxy;

    public JobStarter(SymbolCatalog symbols, StrategyService strategies, FeeTemplateService fees,
            TradeEventProxy proxy) {
        this.symbols = symbols;
        this.strategies = strategies;
        this.fees = fees;
        this.proxy = proxy;
    }

    public Job prepare(JobStart start) {
        if (start == null) {
            start = new JobStart();
        }
        if (start.getType() == null) {
            throw new IllegalArgumentException("type is required");
        }
        if (start.getStrategyId() == null || start.getStrategyId().trim().isEmpty()) {
            throw new IllegalArgumentException("strategyId is required");
        }
        StrategyRun strategy = new StrategyRun();
        strategy.setStrategyId(start.getStrategyId().trim());
        strategies.applyTo(strategy);
        if (!strategy.hasRuleSpec()) {
            throw new IllegalArgumentException("strategyId is required");
        }

        ListedSymbol listed = resolveListed(start.getSymbol());
        String periodText = blank(start.getPeriod()) ? "1d" : start.getPeriod().trim();
        Period period = symbols.requirePeriod(listed.getSymbol(), periodText);
        FeeTemplate template = fees.resolve(listed, start.getFeeTemplateId());
        TradingConfig trading = fees.tradingConfig(start.getInitialBalance(), template);
        BrokerKind brokerKind = brokerKind(start);

        String startDate = start.getStartDate();
        String endDate = start.getEndDate();
        if (start.getType() == TradeMode.BACKTEST) {
            startDate = blank(startDate) ? "20240101" : startDate.trim();
            endDate = blank(endDate) ? "20241001" : endDate.trim();
            JobDates.parseDate(startDate);
            JobDates.parseDate(endDate);
        }
        long pollSeconds = start.getPollSeconds() == null || start.getPollSeconds() <= 0 ? DEFAULT_POLL_SECONDS
                : start.getPollSeconds();

        strategy.setSymbol(listed.getSymbol());
        strategy.setPeriod(period.getDesc());
        strategy.setStartDate(startDate);
        strategy.setEndDate(endDate);
        strategy.setInitialBalance(trading.getInitialBalance());
        strategy.setFeeTemplateId(template.getId());
        strategy.setFeeTemplateName(template.getName());
        strategy.setFeeMode(FeeMode.from(template.getFeeMode()).name());
        strategy.setFeeValue(template.getFeeValue());

        long now = System.currentTimeMillis();
        Job job = new Job();
        job.setId(newId());
        job.setType(start.getType());
        job.setStatus(JobStatus.RUNNING);
        job.setSymbol(listed.getSymbol());
        job.setPeriod(period.getDesc());
        job.setStrategyId(strategy.getStrategyId());
        job.setStrategy(strategy.getStrategyName());
        job.setInitialBalance(trading.getInitialBalance());
        job.setFeeTemplateId(template.getId());
        job.setFeeTemplateName(template.getName());
        job.setFeeMode(strategy.getFeeMode());
        job.setFeeValue(strategy.getFeeValue());
        job.setBuyPct(strategy.getBuyPct());
        job.setAddPct(strategy.getAddPct());
        job.setSellPct(strategy.getSellPct());
        job.setMaxPositionPct(strategy.getMaxPositionPct());
        job.setStopLossPct(strategy.getStopLossPct());
        job.setTakeProfitPct(strategy.getTakeProfitPct());
        job.setTrailStopPct(strategy.getTrailStopPct());
        job.setStartDate(startDate);
        job.setEndDate(endDate);
        job.setPollSeconds(Long.valueOf(pollSeconds));
        job.setCreatedAt(now);
        job.setUpdatedAt(now);
        job.setStrategyRun(strategy);
        job.setTrading(trading);
        job.setBrokerKind(brokerKind);
        return job;
    }

    public void create(Job job, CompiledStrategy strategy, ExecutorConfig config) {
        if (job == null) {
            throw new IllegalArgumentException("job is required");
        }
        if (strategy == null || strategy.getStrategy() == null) {
            throw new IllegalArgumentException("strategy is required");
        }
        if (config == null) {
            throw new IllegalArgumentException("executor config is required");
        }
        if (job.getTrading() == null || job.getBrokerKind() == null) {
            throw new IllegalArgumentException("job start config is required");
        }
        Symbol symbol = symbols.requireMarketSymbol(job.getSymbol());
        Period period = symbols.requirePeriod(job.getSymbol(), job.getPeriod());
        proxy.onEvent(TradeEvent.create(new TradeNew(job.getId(), job.getType(), symbol, period, job.getTrading(),
                strategy.getStrategy(), config, job.getBrokerKind())));
    }

    private BrokerKind brokerKind(JobStart start) {
        if (start.getType() == TradeMode.LIVE) {
            BrokerKind kind = start.getBrokerKind();
            if (kind == null || kind == BrokerKind.MOCK) {
                throw new IllegalArgumentException("live broker is required");
            }
            return kind;
        }
        return BrokerKind.MOCK;
    }

    private ListedSymbol resolveListed(String rawSymbol) {
        if (blank(rawSymbol)) {
            return firstListedSymbol();
        }
        return symbols.require(rawSymbol);
    }

    private ListedSymbol firstListedSymbol() {
        List<ListedSymbol> listed = symbols.listEnabled();
        if (listed.isEmpty()) {
            throw new IllegalArgumentException("symbol is required");
        }
        return listed.get(0);
    }

    private static String newId() {
        return UUID.randomUUID().toString().replace("-", "").substring(0, 16);
    }

    private static boolean blank(String value) {
        return value == null || value.trim().isEmpty();
    }
}
