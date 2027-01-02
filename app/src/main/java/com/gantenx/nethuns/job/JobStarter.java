package com.gantenx.nethuns.job;

import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import com.gantenx.nethuns.strategy.StrategyRun;
import com.gantenx.nethuns.strategy.CompiledStrategy;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.config.FeeMode;
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.engine.executor.BrokerKind;
import com.gantenx.nethuns.engine.executor.TradeEvent;
import com.gantenx.nethuns.engine.executor.TradeEventProxy;
import com.gantenx.nethuns.engine.executor.TradeMode;
import com.gantenx.nethuns.engine.executor.TradeNew;
import com.gantenx.nethuns.fee.FeeTemplate;
import com.gantenx.nethuns.fee.FeeTemplateService;
import com.gantenx.nethuns.strategy.StrategyService;
import com.gantenx.nethuns.symbol.ListedSymbol;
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

    public PreparedJob prepare(JobStart start) {
        JobStart body = start == null ? new JobStart() : start;
        if (body.getType() == null) {
            throw new IllegalArgumentException("type is required");
        }
        if (body.getStrategyId() == null || body.getStrategyId().trim().isEmpty()) {
            throw new IllegalArgumentException("strategyId is required");
        }
        StrategyRun strategy = new StrategyRun();
        strategy.setStrategyId(body.getStrategyId().trim());
        strategies.applyTo(strategy);
        if (!strategy.hasRuleSpec()) {
            throw new IllegalArgumentException("strategyId is required");
        }

        ListedSymbol listed = resolveListed(body.getSymbol());
        String periodText = blank(body.getPeriod()) ? "1d" : body.getPeriod().trim();
        Period period = symbols.requirePeriod(listed.getSymbol(), periodText);
        Symbol symbol = symbols.requireMarketSymbol(listed.getSymbol());
        FeeTemplate template = fees.resolve(listed, body.getFeeTemplateId());
        TradingConfig trading = fees.tradingConfig(body.getInitialBalance(), template);
        BrokerKind brokerKind = brokerKind(body);

        String startDate = body.getStartDate();
        String endDate = body.getEndDate();
        if (body.getType() == TradeMode.BACKTEST) {
            startDate = blank(startDate) ? "20240101" : startDate.trim();
            endDate = blank(endDate) ? "20241001" : endDate.trim();
            JobDates.parseDate(startDate);
            JobDates.parseDate(endDate);
        }
        long pollSeconds = body.getPollSeconds() == null || body.getPollSeconds() <= 0 ? DEFAULT_POLL_SECONDS
                : body.getPollSeconds();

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
        job.setType(body.getType());
        job.setStatus(JobStatus.RUNNING);
        job.setSymbol(listed.getSymbol());
        job.setPeriod(period.getDesc());
        job.setStrategyId(strategy.getStrategyId());
        job.setStrategy(strategy.getStrategyName());
        job.setInitialBalance(trading.getInitialBalance());
        job.setFeeTemplateId(template.getId());
        job.setStartDate(startDate);
        job.setEndDate(endDate);
        job.setPollSeconds(Long.valueOf(pollSeconds));
        job.setCreatedAt(now);
        job.setUpdatedAt(now);
        return new PreparedJob(job, listed, symbol, period, strategy, template, trading, brokerKind, pollSeconds);
    }

    public void create(PreparedJob job, CompiledStrategy strategy, ExecutorConfig config) {
        if (job == null || job.getJob() == null) {
            throw new IllegalArgumentException("job is required");
        }
        if (strategy == null || strategy.getStrategy() == null) {
            throw new IllegalArgumentException("strategy is required");
        }
        if (config == null) {
            throw new IllegalArgumentException("executor config is required");
        }
        proxy.onEvent(TradeEvent.create(new TradeNew(job.getJob().getId(), job.getJob().getType(), job.getSymbol(),
                job.getPeriod(), job.getTrading(), strategy.getStrategy(), config, job.getBrokerKind())));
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
