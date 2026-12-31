package com.gantenx.nethuns.engine;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import com.gantenx.nethuns.commons.enums.Proportion;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.engine.manager.*;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.Position;
import com.gantenx.nethuns.engine.model.Trade;
import com.gantenx.nethuns.engine.model.TradeRecord;
import com.gantenx.nethuns.engine.provider.KlinePriceProvider;
import com.gantenx.nethuns.engine.provider.MutableKlinePriceProvider;
import com.gantenx.nethuns.engine.provider.PriceProvider;
import com.gantenx.nethuns.engine.result.SellResult;

/**
 * 重构后的交易引擎
 * 使用组件化架构，职责分离清晰
 */
public class TradeEngine {

    // 组件管理器
    private final TimeManager timeManager;
    private final BalanceManager balanceManager;
    private final FeeCalculator feeCalculator;
    private final PriceProvider priceProvider;
    private final PositionManager positionManager;
    private final OrderManager orderManager;
    private final TradingConfig config;
    private final MutableKlinePriceProvider mutablePriceProvider;

    /**
     * 构造器
     *
     * @param timestamps 交易时间序列
     * @param klineMap   K线数据
     */
    public TradeEngine(List<Long> timestamps, Map<Symbol, Map<Long, Candle>> klineMap) {
        this(timestamps, klineMap, new TradingConfig());
    }

    /**
     * 构造器（带配置）
     *
     * @param timestamps 交易时间序列
     * @param klineMap   K线数据
     * @param config     交易配置
     */
    public TradeEngine(List<Long> timestamps, Map<Symbol, Map<Long, Candle>> klineMap, TradingConfig config) {
        this.config = config;
        this.timeManager = new TimeManager(timestamps);
        this.balanceManager = new BalanceManager(config.getInitialBalance(), config.getEpsilon());
        this.feeCalculator = new FeeCalculator(config);
        this.priceProvider = new KlinePriceProvider(klineMap);
        this.mutablePriceProvider = null;
        this.positionManager = new PositionManager(config.getEpsilon());
        this.orderManager = new OrderManager();
    }

    /**
     * 仿真盘账本：时间序列和 K 线随行情推进追加。
     */
    public TradeEngine(TradingConfig config) {
        this.config = config;
        this.timeManager = new TimeManager();
        this.balanceManager = new BalanceManager(config.getInitialBalance(), config.getEpsilon());
        this.feeCalculator = new FeeCalculator(config);
        this.mutablePriceProvider = new MutableKlinePriceProvider();
        this.priceProvider = this.mutablePriceProvider;
        this.positionManager = new PositionManager(config.getEpsilon());
        this.orderManager = new OrderManager();
    }

    /**
     * 推进到一根新的 K 线，成交价使用该 bar 开盘价。
     */
    public long advance(Symbol symbol, Candle candle) {
        if (mutablePriceProvider == null) {
            throw new IllegalStateException("Only a paper ledger can advance with live bars");
        }
        if (candle == null) {
            throw new IllegalArgumentException("Candle cannot be null");
        }
        mutablePriceProvider.put(symbol, candle);
        timeManager.append(candle.getTimestamp());
        return timeManager.next();
    }

    /**
     * 是否还有下一个交易周期
     */
    public boolean hasNext() {
        return timeManager.hasNext();
    }

    /**
     * 开启下一个交易周期
     */
    public long next() {
        return timeManager.next();
    }

    /**
     * 按比例买入
     *
     * @param symbol     交易标的
     * @param proportion 买入比例
     */
    public void buy(Symbol symbol, Proportion proportion) {
        validateTrading();

        BigDecimal amount = DecimalUtils.divide(DecimalUtils.multiply(balanceManager.getBalance(), DecimalUtils.of(proportion.getValue())),
                DecimalUtils.HUNDRED);
        BigDecimal price = getCurrentPrice(symbol);
        BigDecimal maxQuantity = feeCalculator.calculateMaxQuantity(amount, price);

        buy(symbol, maxQuantity);
    }

    /**
     * 买入指定数量
     *
     * @param symbol   交易标的
     * @param quantity 买入数量
     */
    public void buy(Symbol symbol, BigDecimal quantity) {
        validateTrading();

        if (quantity == null || DecimalUtils.le(quantity, DecimalUtils.ZERO)) {
            return;
        }

        BigDecimal price = getCurrentPrice(symbol);
        BigDecimal buyFee = feeCalculator.calculateFee(quantity, price);
        BigDecimal totalCost = DecimalUtils.add(DecimalUtils.multiply(quantity, price), buyFee);

        if (balanceManager.canAfford(totalCost)) {
            balanceManager.deduct(totalCost);
            feeCalculator.addFee(buyFee);

            Order buyOrder = orderManager.createBuyOrder(symbol, quantity, price, timeManager.getCurrentTimestamp());
            buyOrder.setFee(buyFee);
            positionManager.addPosition(symbol, buyOrder, buyFee);
        }
    }

    /**
     * 按比例卖出
     *
     * @param symbol     交易标的
     * @param proportion 卖出比例
     */
    public void sell(Symbol symbol, Proportion proportion) {
        validateTrading();

        BigDecimal totalQuantity = positionManager.getTotalQuantity(symbol);
        if (DecimalUtils.le(totalQuantity, DecimalUtils.ZERO)) {
            return;
        }

        BigDecimal sellQuantity = DecimalUtils.divide(
                DecimalUtils.multiply(totalQuantity, DecimalUtils.of(proportion.getValue())), DecimalUtils.HUNDRED);
        sell(symbol, sellQuantity);
    }

    /**
     * 卖出指定数量
     *
     * @param symbol   交易标的
     * @param quantity 卖出数量
     */
    public void sell(Symbol symbol, BigDecimal quantity) {
        validateTrading();

        if (quantity == null || DecimalUtils.le(quantity, DecimalUtils.ZERO)) {
            return;
        }

        BigDecimal heldQuantity = positionManager.getTotalQuantity(symbol);
        if (DecimalUtils.le(heldQuantity, DecimalUtils.ZERO)) {
            return;
        }

        BigDecimal sellQuantity = DecimalUtils.min(quantity, heldQuantity);
        BigDecimal price = getCurrentPrice(symbol);
        Order sellOrder =
                orderManager.createSellOrder(symbol, sellQuantity, price, timeManager.getCurrentTimestamp());
        BigDecimal sellFee = feeCalculator.calculateFee(sellQuantity, price);

        SellResult result = positionManager.sellQuantity(symbol, sellQuantity, price, sellOrder.getOrderId(),
                timeManager.getCurrentTimestamp(), sellFee);

        if (result.isEmpty()) {
            return;
        }

        // 将交易记录添加到订单管理器
        for (Trade trade : result.getTrades()) {
            orderManager.addTrade(trade);
        }
        feeCalculator.addFee(sellFee);
        sellOrder.setFee(sellFee);

        // 将扣费后的收入添加到余额
        balanceManager.add(result.getTotalRevenue());
    }

    /**
     * 获取当前余额
     */
    public BigDecimal getBalance() {
        return balanceManager.getBalance();
    }

    /**
     * 获取指定标的的持仓数量
     */
    public BigDecimal getQuantity(Symbol symbol) {
        return positionManager.getTotalQuantity(symbol);
    }

    /**
     * 获取指定标的的所有仓位
     */
    public List<Position> getPositions(Symbol symbol) {
        return positionManager.getPositions(symbol);
    }

    public List<Order> getOrders() {
        return orderManager.getAllOrders();
    }

    public List<Trade> getTrades() {
        return orderManager.getAllTrades();
    }

    public BigDecimal getTotalFees() {
        return feeCalculator.getTotalFees();
    }

    /**
     * 获取持仓总价值
     */
    public BigDecimal getPositionAsset() {
        return positionManager.getTotalPositionValue(this::getCurrentPrice);
    }

    /**
     * 结束交易，清仓并生成交易记录
     */
    public TradeRecord exit() {
        // 清仓所有持仓
        for (Symbol symbol : positionManager.getHeldSymbols()) {
            sell(symbol, Proportion.PROPORTION_OF_100);
        }

        // 生成交易记录
        TradeRecord tradeRecord = new TradeRecord();
        tradeRecord.setBalance(balanceManager.getBalance());
        tradeRecord.setInitialBalance(balanceManager.getInitialBalance());
        tradeRecord.setFeeCount(feeCalculator.getTotalFees());
        tradeRecord.setOrders(orderManager.getAllOrders());

        // 获取所有交易记录（从订单管理器中获取）
        List<Trade> allTrades = orderManager.getAllTrades();
        tradeRecord.setRecords(allTrades);

        return tradeRecord;
    }

    /**
     * 获取当前价格
     */
    public BigDecimal getCurrentPrice(Symbol symbol) {
        return priceProvider.getPrice(symbol, timeManager.getCurrentTimestamp());
    }

    /**
     * 验证交易状态
     */
    private void validateTrading() {
        // 这里可以添加交易前的验证逻辑
        // 例如检查是否在交易时间内等
    }

    /**
     * 获取配置信息
     */
    public TradingConfig getConfig() {
        return config;
    }

    /**
     * 获取交易统计信息
     */
    public String getStatistics() {
        return String.format(
                "TradeEngine Statistics:\n" + "  %s\n" + "  %s\n" + "  %s\n" + "  %s\n" + "  %s\n"
                        + "  Progress: %s%%",
                balanceManager.toString(), feeCalculator.toString(), positionManager.toString(),
                orderManager.toString(), timeManager.toString(), DecimalUtils.plain(timeManager.getProgress()));
    }
}
