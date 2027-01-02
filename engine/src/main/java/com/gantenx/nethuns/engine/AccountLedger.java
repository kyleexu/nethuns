package com.gantenx.nethuns.engine;

import java.math.BigDecimal;
import java.util.HashMap;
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
import com.gantenx.nethuns.engine.provider.MutableKlinePriceProvider;
import com.gantenx.nethuns.engine.result.SellResult;

import lombok.Getter;

/**
 * 本地账本交易引擎。时间序列和 K 线随 {@link #advance} 追加，成交价使用当前 bar 开盘价。
 */
public class AccountLedger {

    private final TimeManager timeManager;
    private final BalanceManager balanceManager;
    private final FeeCalculator feeCalculator;
    private final MutableKlinePriceProvider priceProvider;
    private final PositionManager positionManager;
    private final OrderManager orderManager;
    private final Map<Symbol, Candle> lastCandles = new HashMap<Symbol, Candle>();
    @Getter
    private final TradingConfig config;

    /**
     * 空账本。由调用方按 bar 推进。
     */
    public AccountLedger(TradingConfig config) {
        this.config = config;
        this.timeManager = new TimeManager();
        this.balanceManager = new BalanceManager(config.getInitialBalance(), config.getEpsilon());
        this.feeCalculator = new FeeCalculator(config);
        this.priceProvider = new MutableKlinePriceProvider();
        this.positionManager = new PositionManager(config.getEpsilon());
        this.orderManager = new OrderManager();
    }

    /**
     * 推进到一根新的 K 线，成交价使用该 bar 开盘价。
     * 同一时间戳可以补上其他标的的 K 线，但不能重复推进同一标的。
     */
    public long advance(Symbol symbol, Candle candle) {
        if (candle == null) {
            throw new IllegalArgumentException("Candle cannot be null");
        }
        if (timeManager.hasStarted() && timeManager.getCurrentTimestamp() == candle.getTimestamp()) {
            if (priceProvider.hasPrice(symbol, candle.getTimestamp())) {
                throw new IllegalArgumentException("Timestamps must be in ascending order");
            }
            priceProvider.put(symbol, candle);
            lastCandles.put(symbol, candle);
            return candle.getTimestamp();
        }
        priceProvider.put(symbol, candle);
        lastCandles.put(symbol, candle);
        timeManager.append(candle.getTimestamp());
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
        for (Symbol symbol : positionManager.getHeldSymbols()) {
            sell(symbol, Proportion.PROPORTION_OF_100);
        }
        return exportRecord();
    }

    /**
     * 导出当前账本，不清仓。
     */
    public TradeRecord exportRecord() {
        TradeRecord tradeRecord = new TradeRecord();
        tradeRecord.setBalance(balanceManager.getBalance());
        tradeRecord.setCash(balanceManager.getBalance());
        tradeRecord.setInitialBalance(balanceManager.getInitialBalance());
        tradeRecord.setFeeCount(feeCalculator.getTotalFees());
        tradeRecord.setOrders(orderManager.getAllOrders());
        tradeRecord.setRecords(orderManager.getAllTrades());
        return tradeRecord;
    }

    /**
     * 获取当前价格。成交使用开盘价。
     */
    public BigDecimal getCurrentPrice(Symbol symbol) {
        return priceProvider.getPrice(symbol, timeManager.getCurrentTimestamp());
    }

    /**
     * 最近一次推进到该标的的收盘价。停止估值使用这个价格。
     */
    public BigDecimal getCurrentClose(Symbol symbol) {
        Candle candle = lastCandles.get(symbol);
        if (candle == null || candle.getClose() == null) {
            throw new IllegalStateException("No close price for " + symbol);
        }
        return candle.getClose();
    }

    public BigDecimal estimateFee(BigDecimal quantity, BigDecimal price) {
        if (quantity == null || DecimalUtils.le(quantity, DecimalUtils.ZERO)) {
            return DecimalUtils.ZERO;
        }
        return feeCalculator.calculateFee(quantity, price);
    }

    /**
     * 验证交易状态
     */
    private void validateTrading() {
        // 这里可以添加交易前的验证逻辑
        // 例如检查是否在交易时间内等
    }

    /**
     * 获取交易统计信息
     */
    public String getStatistics() {
        return String.format(
                "AccountLedger Statistics:\n" + "  %s\n" + "  %s\n" + "  %s\n" + "  %s\n" + "  %s\n"
                        + "  Progress: %s%%",
                balanceManager.toString(), feeCalculator.toString(), positionManager.toString(),
                orderManager.toString(), timeManager.toString(), DecimalUtils.plain(timeManager.getProgress()));
    }
}
