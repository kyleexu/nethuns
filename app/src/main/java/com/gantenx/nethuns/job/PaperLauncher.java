package com.gantenx.nethuns.job;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import com.gantenx.nethuns.commons.JobNotFoundException;
import com.gantenx.nethuns.commons.enums.JobStatus;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.controller.model.IdResponse;
import com.gantenx.nethuns.engine.broker.AccountSnapshot;
import com.gantenx.nethuns.engine.broker.LedgerBroker;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.executor.PaperLiveSession;
import com.gantenx.nethuns.engine.executor.TradeEvent;
import com.gantenx.nethuns.engine.executor.TradeEventProxy;
import com.gantenx.nethuns.commons.enums.TradeMode;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.Position;
import com.gantenx.nethuns.engine.model.ReportTrade;
import com.gantenx.nethuns.engine.model.Trade;
import com.gantenx.nethuns.engine.model.TradeRecord;
import com.gantenx.nethuns.model.fee.FeeTemplate;
import com.gantenx.nethuns.fee.FeeTemplateService;
import com.gantenx.nethuns.model.job.Job;
import com.gantenx.nethuns.model.job.JobOrder;
import com.gantenx.nethuns.model.job.JobPosition;
import com.gantenx.nethuns.market.MarketData;
import com.gantenx.nethuns.persistence.JobRepository;

import static com.gantenx.nethuns.model.converter.JobConverter.toJob;
import static com.gantenx.nethuns.model.converter.JobConverter.toJobs;
import static com.gantenx.nethuns.model.converter.JobConverter.toRow;
import com.gantenx.nethuns.engine.export.ReportPayloadBuilder;
import com.gantenx.nethuns.strategy.model.CompiledStrategy;
import com.gantenx.nethuns.strategy.model.SavedStrategy;
import com.gantenx.nethuns.strategy.service.StrategyService;
import com.gantenx.nethuns.symbol.SymbolCatalog;
import lombok.extern.slf4j.Slf4j;

/**
 * 仿真在创建执行器之后的运行：预热，再接入实时行情。
 */
@Slf4j
public final class PaperLauncher {

    private final MarketData marketData;
    private final JobRepository jobs;
    private final JobOrderStore orders;
    private final FeeTemplateService fees;
    private final StrategyService strategies;
    private final TradeEventProxy proxy;
    private final SymbolCatalog symbols;
    private final ConcurrentHashMap<String, LiveJob> live = new ConcurrentHashMap<String, LiveJob>();

    public PaperLauncher(MarketData marketData, JobRepository jobs, JobOrderStore orders, FeeTemplateService fees,
            StrategyService strategies, TradeEventProxy proxy, SymbolCatalog symbols) {
        this.marketData = marketData;
        this.jobs = jobs;
        this.orders = orders;
        this.fees = fees;
        this.strategies = strategies;
        this.proxy = proxy;
        this.symbols = symbols;
    }

    Map<Long, Candle> bars(Job job) {
        Symbol symbol = symbols.requireMarketSymbol(job.getSymbol());
        Period period = symbols.requirePeriod(job.getSymbol(), job.getPeriod());
        Map<Long, Candle> bars = new TreeMap<Long, Candle>(fetchCompletedBars(symbol, period));
        if (bars.isEmpty()) {
            throw new IllegalStateException("No completed bars available for paper live session");
        }
        return bars;
    }

    Job begin(Job job, CompiledStrategy strategy, Map<Long, Candle> bars, ExecutorConfig config) {
        PaperLiveSession session = warm(job.getId(), bars, strategy);
        return register(hold(job, session, config));
    }

    private Job register(LiveJob job) {
        persist(job, JobStatus.RUNNING);
        live.put(job.id, job);
        job.feed.attach();
        startWorker(job);
        return valuedSnapshot(job, JobStatus.RUNNING);
    }

    synchronized Job stop(String id) {
        LiveJob job = live.get(id);
        if (job != null) {
            return stopLive(job);
        }
        return stopSaved(id);
    }

    private Job stopLive(LiveJob job) {
        job.running = false;
        job.feed.detach();
        if (job.worker != null) {
            job.worker.interrupt();
            job.worker = null;
        }
        proxy.onEvent(TradeEvent.stop(job.id));
        persist(job, JobStatus.STOPPED);
        live.remove(job.id);
        jobs.markPaperStopped(job.id);
        Job snapshot = valuedSnapshot(job, JobStatus.STOPPED);
        proxy.release(job.id);
        return snapshot;
    }

    private Job stopSaved(String id) {
        Job job = require(id);
        if (job.getStatus() == JobStatus.RUNNING) {
            jobs.markPaperStopped(id);
            job.setStatus(JobStatus.STOPPED);
        }
        return job;
    }

    List<Job> list() {
        List<Job> rows = new ArrayList<Job>();
        for (Job job : toJobs(jobs.list(TradeMode.PAPER.name()))) {
            fillPaper(job);
            if (running(job.getId())) {
                rows.add(runningSummary(job.getId()));
            } else {
                if (job.getStatus() == JobStatus.RUNNING) {
                    job.setStatus(JobStatus.STOPPED);
                }
                rows.add(summary(fillStrategy(job)));
            }
        }
        return rows;
    }

    private boolean running(String id) {
        LiveJob job = live.get(id);
        return job != null && job.running;
    }

    private Job runningSummary(String id) {
        LiveJob job = live.get(id);
        return summary(liveSnapshot(job, JobStatus.RUNNING));
    }

    Job get(String id) {
        LiveJob job = live.get(id);
        if (job != null && job.running) {
            return valuedSnapshot(job, JobStatus.RUNNING);
        }
        return withEquity(fillStrategy(require(id)));
    }

    synchronized IdResponse delete(String id) {
        LiveJob job = live.get(id);
        if (job != null && job.running) {
            throw new IllegalStateException("paper session is still running");
        }
        require(id);
        orders.delete(id);
        jobs.delete(id, TradeMode.PAPER.name());
        live.remove(id);
        return IdResponse.of(id);
    }

    void shutdown() {
        for (String id : new ArrayList<String>(live.keySet())) {
            try {
                stop(id);
            } catch (RuntimeException e) {
                log.warn("PAPER live shutdown failed: {}", e.getMessage());
            }
        }
    }

    private LiveJob hold(Job job, PaperLiveSession session, ExecutorConfig config) {
        Symbol symbol = symbols.requireMarketSymbol(job.getSymbol());
        Period period = symbols.requirePeriod(job.getSymbol(), job.getPeriod());
        return new LiveJob(job, symbol, period, session, config,
                (LedgerBroker) proxy.runtime(job.getId()).getBroker());
    }

    private PaperLiveSession warm(String jobId, Map<Long, Candle> bars, final CompiledStrategy strategy) {
        PaperLiveSession session = new PaperLiveSession(proxy, jobId, bars, new Runnable() {
            @Override
            public void run() {
                strategy.refresh();
            }
        });
        session.warmup();
        return session;
    }

    private void loop(LiveJob job) {
        try {
            while (job.running) {
                Candle closed;
                try {
                    closed = job.feed.poll(job.pollSeconds);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
                if (!job.running) {
                    break;
                }
                try {
                    if (closed != null) {
                        ingestClosed(job, closed);
                        Candle extra;
                        while ((extra = job.feed.poll()) != null) {
                            ingestClosed(job, extra);
                        }
                    } else {
                        job.session.ingest(fetchCompletedBars(job.symbol, job.period));
                    }
                    if (job.session.getRuntime().isStopped()) {
                        stop(job.id);
                        break;
                    }
                    persist(job, JobStatus.RUNNING);
                } catch (RuntimeException e) {
                    log.warn("PAPER live advance failed, will retry: {}", e.getMessage());
                }
            }
        } finally {
            job.feed.detach();
        }
    }

    private void ingestClosed(LiveJob job, Candle candle) {
        if (candle == null || candle.getTimestamp() <= job.session.getLastTimestamp()) {
            return;
        }
        if (!JobService.completed(candle, job.period, System.currentTimeMillis())) {
            return;
        }
        Map<Long, Candle> bars = new TreeMap<Long, Candle>();
        bars.put(candle.getTimestamp(), candle);
        job.session.ingest(bars);
    }

    private void persist(LiveJob job, JobStatus status) {
        if (job.broker == null || job.session == null) {
            return;
        }
        Job snapshot = valuedSnapshot(job, status);
        savePaperSnapshot(snapshot, job.broker.currentOrders(), job.broker.currentTrades());
    }

    private Job liveSnapshot(LiveJob job, JobStatus status) {
        AccountSnapshot account = job.broker.snapshot(job.symbol);
        Job snapshot = new Job();
        snapshot.setId(job.id);
        snapshot.setType(TradeMode.PAPER);
        snapshot.setStatus(status);
        snapshot.setSymbol(job.symbol.name());
        snapshot.setStrategyId(job.strategyId);
        snapshot.setStrategy(job.strategyName);
        snapshot.setPeriod(job.period == null ? "1d" : job.period.getDesc());
        snapshot.setPollSeconds(job.pollSeconds);
        snapshot.setBalance(job.broker.getBalance());
        snapshot.setQuantity(job.broker.currentQuantity(job.symbol));
        BigDecimal lastPrice = account.getCurrentPrice(job.symbol);
        if (status == JobStatus.STOPPED) {
            proxy.onEvent(TradeEvent.stop(job.id));
            lastPrice = stopPrice(job, lastPrice);
        }
        snapshot.setLastPrice(lastPrice);
        snapshot.setLastTimestamp(job.session.getLastTimestamp());
        snapshot.setStartedAt(job.startedAt);
        snapshot.setUpdatedAt(System.currentTimeMillis());
        if (status == JobStatus.STOPPED) {
            snapshot.setEndedAt(snapshot.getUpdatedAt());
        }
        snapshot.setInitialBalance(job.initialBalance);
        snapshot.setFeeTemplateId(job.feeTemplateId);
        snapshot.setFeeTemplateName(job.feeTemplateName);
        snapshot.setFeeMode(job.feeMode);
        snapshot.setFeeValue(job.feeValue);
        snapshot.setBuyPct(job.buyPct);
        snapshot.setAddPct(job.addPct);
        snapshot.setSellPct(job.sellPct);
        snapshot.setMaxPositionPct(job.maxPositionPct);
        snapshot.setStopLossPct(job.stopLossPct);
        snapshot.setTakeProfitPct(job.takeProfitPct);
        snapshot.setTrailStopPct(job.trailStopPct);
        snapshot.setFees(job.broker.getTotalFees());
        List<Order> orders = job.broker.currentOrders();
        List<Trade> trades = job.broker.currentTrades();
        snapshot.setOrders(orderRows(orders));
        snapshot.setTrades(tradeRows(trades));
        snapshot.setPositions(positionRows(job.broker.currentPositions(job.symbol)));
        snapshot.setOrderCount(orders == null ? 0 : orders.size());
        snapshot.setTradeCount(trades == null ? 0 : trades.size());
        return snapshot;
    }

    private static BigDecimal stopPrice(LiveJob job, BigDecimal lastPrice) {
        TradeRecord trades = job.session.getRuntime().getTradeRecord();
        if (trades.getStopPrice() != null && DecimalUtils.isPositive(trades.getStopPrice())) {
            return trades.getStopPrice();
        }
        return lastPrice;
    }

    private Job valuedSnapshot(LiveJob job, JobStatus status) {
        Job snapshot = withEquity(liveSnapshot(job, status));
        if (status == JobStatus.STOPPED && job.session != null) {
            proxy.onEvent(TradeEvent.stop(job.id));
            TradeRecord trades = job.session.getRuntime().getTradeRecord();
            if (trades.getBalance() != null) {
                snapshot.setEquity(trades.getBalance());
                BigDecimal initialBalance = snapshot.getInitialBalance();
                if (initialBalance == null || DecimalUtils.le(initialBalance, DecimalUtils.ZERO)) {
                    initialBalance = FeeTemplateService.DEFAULT_INITIAL_BALANCE;
                }
                snapshot.setReturnPct(DecimalUtils.multiply(
                        DecimalUtils.subtract(DecimalUtils.divide(trades.getBalance(), initialBalance), DecimalUtils.ONE),
                        DecimalUtils.HUNDRED));
            }
        }
        return snapshot;
    }

    private Job require(String id) {
        Job job = loadPaper(id);
        if (job == null) {
            throw new JobNotFoundException("paper session not found");
        }
        if (job.getStatus() == JobStatus.RUNNING) {
            job.setStatus(JobStatus.STOPPED);
        }
        return fillStrategy(job);
    }

    private Job fillStrategy(Job job) {
        if (job == null || job.getStrategyId() == null || job.getStrategyId().trim().isEmpty()) {
            return job;
        }
        try {
            SavedStrategy strategy = strategies.get(job.getStrategyId());
            job.setStrategy(strategy.getName());
            job.setBuyPct(strategy.getBuyPct());
            job.setAddPct(strategy.getAddPct() == null ? strategy.getBuyPct() : strategy.getAddPct());
            job.setSellPct(strategy.getSellPct());
            job.setMaxPositionPct(strategy.getMaxPositionPct());
            job.setStopLossPct(strategy.getStopLossPct());
            job.setTakeProfitPct(strategy.getTakeProfitPct());
            job.setTrailStopPct(strategy.getTrailStopPct());
        } catch (RuntimeException ignored) {
            // Strategy may have been deleted after the run.
        }
        return job;
    }

    private Map<Long, Candle> fetchCompletedBars(Symbol symbol, Period period) {
        long end = System.currentTimeMillis();
        long start = end - JobService.lookbackDays(period) * 24L * 3600 * 1000;
        return JobService.completedBars(marketData.getKLineMap(symbol, period, start, end), period, end);
    }

    private void startWorker(final LiveJob job) {
        job.worker = new Thread(new Runnable() {
            @Override
            public void run() {
                loop(job);
            }
        }, "paper-live-" + job.id);
        job.worker.setDaemon(true);
        job.worker.start();
    }

    public void savePaperSnapshot(Job job, List<Order> ledgerOrders, List<Trade> trades) {
        long now = System.currentTimeMillis();
        job.setType(TradeMode.PAPER);
        job.setUpdatedAt(now);
        if (job.getCreatedAt() == 0L) {
            job.setCreatedAt(now);
        }
        job.setEndedAt(job.getStatus() == JobStatus.STOPPED ? Long.valueOf(now) : null);
        jobs.savePaper(toRow(job));
        orders.replaceLedgerOrders(job.getId(), ledgerOrders);
        orders.replaceTrades(job.getId(), tradeRows(trades));
    }

    public Job loadPaper(String id) {
        Job job = toJob(jobs.find(id, TradeMode.PAPER.name()));
        if (job == null) {
            return null;
        }
        fillPaper(job);
        job.setOrders(orders.loadOrders(id));
        job.setTrades(orders.loadTrades(id, true));
        job.setPositions(JobPositions.open(job.getOrders()));
        return job;
    }

    public void markPaperStopped(String id) {
        jobs.markPaperStopped(id);
    }

    private void fillPaper(Job job) {
        if (job.getPeriod() == null || job.getPeriod().trim().isEmpty()) {
            job.setPeriod("1d");
        }
        if (job.getPollSeconds() == null) {
            job.setPollSeconds(Long.valueOf(0L));
        }
        if (job.getLastTimestamp() == null) {
            job.setLastTimestamp(Long.valueOf(0L));
        }
        BigDecimal initialBalance = job.getInitialBalance();
        if (initialBalance == null || DecimalUtils.le(initialBalance, DecimalUtils.ZERO)) {
            job.setInitialBalance(FeeTemplateService.DEFAULT_INITIAL_BALANCE);
        }
        if (job.getFeeTemplateId() == null || job.getFeeTemplateId().trim().isEmpty()) {
            return;
        }
        FeeTemplate fee = fees.find(job.getFeeTemplateId().trim());
        if (fee != null) {
            job.setFeeTemplateName(fee.getName());
            job.setFeeMode(fee.getFeeMode());
            job.setFeeValue(fee.getFeeValue());
        }
    }

    private static Job summary(Job job) {
        Job row = withEquity(job);
        row.setOrders(new ArrayList<JobOrder>());
        row.setTrades(new ArrayList<ReportTrade>());
        row.setPositions(new ArrayList<JobPosition>());
        return row;
    }

    private static Job withEquity(Job job) {
        BigDecimal balance = DecimalUtils.nz(job.getBalance());
        BigDecimal quantity = DecimalUtils.nz(job.getQuantity());
        BigDecimal lastPrice = DecimalUtils.nz(job.getLastPrice());
        BigDecimal equity = DecimalUtils.add(balance, DecimalUtils.multiply(quantity, lastPrice));
        BigDecimal initialBalance = job.getInitialBalance();
        if (initialBalance == null || DecimalUtils.le(initialBalance, DecimalUtils.ZERO)) {
            initialBalance = FeeTemplateService.DEFAULT_INITIAL_BALANCE;
        }
        job.setInitialBalance(initialBalance);
        job.setEquity(equity);
        job.setReturnPct(DecimalUtils.multiply(DecimalUtils.subtract(DecimalUtils.divide(equity, initialBalance), DecimalUtils.ONE),
                DecimalUtils.HUNDRED));
        return job;
    }

    private static List<ReportTrade> tradeRows(List<Trade> trades) {
        TradeRecord record = new TradeRecord();
        record.setRecords(trades);
        return ReportPayloadBuilder.tradeRows(record);
    }

    private static List<JobOrder> orderRows(List<Order> orders) {
        List<JobOrder> rows = new ArrayList<JobOrder>();
        if (orders == null) {
            return rows;
        }
        for (Order order : orders) {
            JobOrder row = new JobOrder();
            row.setOrderId(order.getOrderId());
            row.setTimestamp(order.getTimestamp());
            row.setSide(order.getType().name());
            row.setPrice(order.getPrice());
            row.setQuantity(order.getQuantity());
            row.setFee(order.getFee());
            row.setBroker(order.getBroker());
            row.setRefOrderId(order.getRefOrderId());
            rows.add(row);
        }
        return rows;
    }

    private static List<JobPosition> positionRows(List<Position> positions) {
        List<JobPosition> rows = new ArrayList<JobPosition>();
        if (positions == null) {
            return rows;
        }
        for (Position position : positions) {
            JobPosition row = new JobPosition();
            row.setOrderId(position.getOrderId());
            row.setPrice(position.getPrice());
            row.setQuantity(position.getQuantity());
            row.setBuyFee(position.getBuyFee());
            row.setT(position.getTimestamp());
            rows.add(row);
        }
        return rows;
    }

    private static final class LiveJob {
        private final String id;
        private final String strategyId;
        private final String strategyName;
        private final Symbol symbol;
        private final Period period;
        private final long pollSeconds;
        private final long startedAt;
        private final BigDecimal initialBalance;
        private final String feeTemplateId;
        private final String feeTemplateName;
        private final String feeMode;
        private final BigDecimal feeValue;
        private final BigDecimal addPct;
        private final BigDecimal buyPct;
        private final BigDecimal sellPct;
        private final BigDecimal maxPositionPct;
        private final BigDecimal stopLossPct;
        private final BigDecimal takeProfitPct;
        private final BigDecimal trailStopPct;
        private volatile boolean running;
        private Thread worker;
        private final PaperLiveSession session;
        private final LedgerBroker broker;
        private final PaperMarketFeed feed;

        private LiveJob(Job job, Symbol symbol, Period period, PaperLiveSession session, ExecutorConfig config,
                LedgerBroker broker) {
            this.id = job.getId();
            this.strategyId = job.getStrategyId();
            this.strategyName = job.getStrategy();
            this.symbol = symbol;
            this.period = period;
            this.pollSeconds = job.getPollSeconds() == null ? JobStarter.DEFAULT_POLL_SECONDS
                    : job.getPollSeconds();
            this.startedAt = job.getCreatedAt();
            this.initialBalance = job.getInitialBalance();
            this.feeTemplateId = job.getFeeTemplateId();
            this.feeTemplateName = job.getFeeTemplateName();
            this.feeMode = job.getFeeMode();
            this.feeValue = job.getFeeValue();
            this.addPct = DecimalUtils.of(config.getDefaultAddProportion().getValue());
            this.buyPct = job.getBuyPct();
            this.sellPct = job.getSellPct();
            this.maxPositionPct = job.getMaxPositionPct();
            this.stopLossPct = job.getStopLossPct();
            this.takeProfitPct = job.getTakeProfitPct();
            this.trailStopPct = job.getTrailStopPct();
            this.broker = broker;
            this.session = session;
            this.feed = new PaperMarketFeed(symbol, period);
            this.running = true;
        }
    }
}
