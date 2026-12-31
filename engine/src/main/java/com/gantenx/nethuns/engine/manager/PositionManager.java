package com.gantenx.nethuns.engine.manager;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.Position;
import com.gantenx.nethuns.engine.model.Trade;
import com.gantenx.nethuns.engine.result.SellResult;

/**
 * 仓位管理器
 * 负责管理交易仓位和生成交易记录
 */
public class PositionManager {

    private final Map<Symbol, List<Position>> positions = new HashMap<>();
    private final BigDecimal epsilon;
    private long recordIdCounter = 0;

    /**
     * 构造器
     *
     * @param epsilon 精度值
     */
    public PositionManager(BigDecimal epsilon) {
        this.epsilon = epsilon;
    }

    /**
     * 添加新仓位
     *
     * @param symbol   交易标的
     * @param buyOrder 买入订单
     * @param buyFee   买入手续费
     * @return 新建的仓位
     */
    public Position addPosition(Symbol symbol, Order buyOrder, BigDecimal buyFee) {
        if (symbol == null) {
            throw new IllegalArgumentException("Symbol cannot be null");
        }
        if (buyOrder == null) {
            throw new IllegalArgumentException("Buy order cannot be null");
        }
        if (buyFee == null || DecimalUtils.isNegative(buyFee)) {
            throw new IllegalArgumentException("Buy fee cannot be negative");
        }

        Position position = new Position(symbol, buyOrder.getOrderId(), buyOrder.getPrice(), buyOrder.getQuantity(),
                buyFee, buyOrder.getTimestamp());

        positions.computeIfAbsent(symbol, k -> new ArrayList<>()).add(position);
        return position;
    }

    /**
     * 获取指定标的的所有仓位（防御性副本）
     *
     * @param symbol 交易标的
     * @return 仓位列表
     */
    public List<Position> getPositions(Symbol symbol) {
        if (symbol == null) {
            return new ArrayList<>();
        }

        return positions.getOrDefault(symbol, Collections.emptyList()).stream().map(this::copyPosition)
                .collect(Collectors.toList());
    }

    /**
     * 获取指定标的的总持仓数量
     *
     * @param symbol 交易标的
     * @return 总持仓数量
     */
    public BigDecimal getTotalQuantity(Symbol symbol) {
        if (symbol == null) {
            return DecimalUtils.ZERO;
        }

        BigDecimal total = DecimalUtils.ZERO;
        for (Position position : positions.getOrDefault(symbol, Collections.emptyList())) {
            total = DecimalUtils.add(total, position.getQuantity());
        }
        return total;
    }

    /**
     * 卖出指定数量的仓位
     *
     * @param symbol        交易标的
     * @param sellQuantity  卖出数量
     * @param sellPrice     卖出价格
     * @param sellOrderId   卖出订单ID
     * @param timestamp     卖出时间戳
     * @return 卖出结果
     */
    public SellResult sellQuantity(Symbol symbol, BigDecimal sellQuantity, BigDecimal sellPrice, long sellOrderId,
            long timestamp) {
        return sellQuantity(symbol, sellQuantity, sellPrice, sellOrderId, timestamp, DecimalUtils.ZERO);
    }

    /**
     * 卖出指定数量的仓位
     *
     * @param symbol        交易标的
     * @param sellQuantity  卖出数量
     * @param sellPrice     卖出价格
     * @param sellOrderId   卖出订单ID
     * @param timestamp     卖出时间戳
     * @param sellFee       本笔卖出手续费
     * @return 卖出结果
     */
    public SellResult sellQuantity(Symbol symbol, BigDecimal sellQuantity, BigDecimal sellPrice, long sellOrderId,
            long timestamp, BigDecimal sellFee) {
        if (symbol == null) {
            throw new IllegalArgumentException("Symbol cannot be null");
        }
        if (sellQuantity == null || DecimalUtils.le(sellQuantity, DecimalUtils.ZERO)) {
            return SellResult.empty();
        }
        if (sellPrice == null || DecimalUtils.le(sellPrice, DecimalUtils.ZERO)) {
            throw new IllegalArgumentException("Sell price must be positive");
        }
        if (sellFee == null || DecimalUtils.isNegative(sellFee)) {
            throw new IllegalArgumentException("Sell fee must be a non-negative valid number");
        }

        List<Position> symbolPositions = positions.get(symbol);
        if (symbolPositions == null || symbolPositions.isEmpty()) {
            return SellResult.empty();
        }

        return executeSell(symbolPositions, sellQuantity, sellPrice, sellOrderId, timestamp, sellFee);
    }

    /**
     * 获取所有持仓标的
     *
     * @return 持仓标的集合
     */
    public Set<Symbol> getHeldSymbols() {
        return positions.entrySet().stream().filter(entry -> !entry.getValue().isEmpty()).map(Map.Entry::getKey)
                .collect(Collectors.toSet());
    }

    /**
     * 计算持仓总价值
     *
     * @param priceFunction 价格获取函数
     * @return 持仓总价值
     */
    public BigDecimal getTotalPositionValue(java.util.function.Function<Symbol, BigDecimal> priceFunction) {
        BigDecimal total = DecimalUtils.ZERO;
        for (Map.Entry<Symbol, List<Position>> entry : positions.entrySet()) {
            Symbol symbol = entry.getKey();
            BigDecimal quantity = getTotalQuantity(symbol);
            BigDecimal price = priceFunction.apply(symbol);
            total = DecimalUtils.add(total, DecimalUtils.multiply(quantity, price));
        }
        return total;
    }

    /**
     * 执行卖出操作
     */
    private SellResult executeSell(List<Position> positions, BigDecimal sellQuantity, BigDecimal sellPrice,
            long sellOrderId, long timestamp, BigDecimal sellFee) {
        List<Trade> trades = new ArrayList<>();
        BigDecimal remainingQuantity = sellQuantity;
        Iterator<Position> iterator = positions.iterator();

        while (iterator.hasNext() && DecimalUtils.gt(remainingQuantity, epsilon)) {
            Position position = iterator.next();

            // 跳过数量为0的仓位
            if (DecimalUtils.lt(DecimalUtils.abs(position.getQuantity()), epsilon)) {
                iterator.remove();
                continue;
            }

            BigDecimal quantityToSell = DecimalUtils.min(position.getQuantity(), remainingQuantity);
            BigDecimal allocatedBuyFee = allocateBuyFee(position, quantityToSell);

            // 创建交易记录
            BigDecimal sliceFee = DecimalUtils.le(sellQuantity, epsilon) ? DecimalUtils.ZERO
                    : DecimalUtils.multiply(sellFee, DecimalUtils.divide(quantityToSell, sellQuantity));
            Trade trade = createTrade(position, quantityToSell, sellPrice, sellOrderId, timestamp, allocatedBuyFee,
                    sliceFee);
            trades.add(trade);

            // 更新仓位数量和剩余买入手续费
            BigDecimal newQuantity = DecimalUtils.subtract(position.getQuantity(), quantityToSell);
            position.setQuantity(newQuantity);
            position.setBuyFee(DecimalUtils.max(DecimalUtils.ZERO, DecimalUtils.subtract(position.getBuyFee(), allocatedBuyFee)));
            remainingQuantity = DecimalUtils.subtract(remainingQuantity, quantityToSell);

            // 如果仓位清空，从列表中移除
            if (DecimalUtils.lt(DecimalUtils.abs(newQuantity), epsilon)) {
                iterator.remove();
            }
        }

        return new SellResult(trades, DecimalUtils.subtract(sellQuantity, remainingQuantity));
    }

    private BigDecimal allocateBuyFee(Position position, BigDecimal quantityToSell) {
        if (DecimalUtils.le(position.getQuantity(), epsilon)) {
            return DecimalUtils.ZERO;
        }
        if (DecimalUtils.near(position.getQuantity(), quantityToSell, epsilon)) {
            return position.getBuyFee();
        }
        return DecimalUtils.multiply(position.getBuyFee(), DecimalUtils.divide(quantityToSell, position.getQuantity()));
    }

    /**
     * 创建交易记录
     */
    private Trade createTrade(Position position, BigDecimal sellQuantity, BigDecimal sellPrice, long sellOrderId,
            long timestamp, BigDecimal allocatedBuyFee, BigDecimal sellFee) {
        Trade trade = new Trade();
        trade.setId(++recordIdCounter);
        trade.setSymbol(position.getSymbol());
        trade.setBuyOrderId(position.getOrderId());
        trade.setSellOrderId(sellOrderId);
        trade.setBuyPrice(position.getPrice());
        trade.setSellPrice(sellPrice);
        trade.setBuyTime(position.getTimestamp());
        trade.setSellTime(timestamp);
        trade.setQuantity(sellQuantity);
        trade.setHoldDays(DateUtils.getDaysBetween(position.getTimestamp(), timestamp));

        BigDecimal cost = DecimalUtils.add(DecimalUtils.multiply(sellQuantity, position.getPrice()), allocatedBuyFee);
        BigDecimal grossRevenue = DecimalUtils.multiply(sellQuantity, sellPrice);
        BigDecimal revenue = DecimalUtils.max(DecimalUtils.ZERO, DecimalUtils.subtract(grossRevenue, sellFee));
        BigDecimal profit = DecimalUtils.subtract(revenue, cost);

        trade.setCost(cost);
        trade.setRevenue(revenue);
        trade.setProfit(profit);
        trade.setProfitRate(DecimalUtils.isPositive(cost) ? DecimalUtils.divide(profit, cost) : DecimalUtils.ZERO);

        return trade;
    }

    /**
     * 创建仓位的防御性副本
     */
    private Position copyPosition(Position original) {
        return new Position(original.getSymbol(), original.getOrderId(), original.getPrice(), original.getQuantity(),
                original.getBuyFee(), original.getTimestamp());
    }

    @Override
    public String toString() {
        int totalPositions = positions.values().stream().mapToInt(List::size).sum();
        return String.format("PositionManager{symbols=%d, totalPositions=%d}", positions.size(), totalPositions);
    }
}
