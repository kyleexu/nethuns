package com.gantenx.nethuns.engine.calculator;

import static com.gantenx.nethuns.commons.constant.Constants.FEE;
import static com.gantenx.nethuns.commons.enums.Side.BUY;
import static com.gantenx.nethuns.commons.enums.Side.SELL;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.CollectionUtils;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.model.Order;

public class AssetCalculator {

    public static Map<Long, BigDecimal> calculateAssetMap(Map<Symbol, Map<Long, Candle>> klineMap, List<Long> timestampList,
            List<Order> orders, BigDecimal init) {
        // 参数验证
        if (CollectionUtils.isEmpty(timestampList) || klineMap == null || init == null || DecimalUtils.isNegative(init)) {
            throw new IllegalArgumentException("Invalid input parameters");
        }

        Map<Long, BigDecimal> assetMap = new TreeMap<>();
        BigDecimal currentBalance = init;
        Map<Symbol, BigDecimal> currentPosition = new HashMap<>();

        // 设置初始资产
        Long startTimestamp = timestampList.get(0);
        assetMap.put(startTimestamp, currentBalance);

        // 按时间戳组织订单
        Map<Long, List<Order>> orderMap = CollectionUtils.toListMap(orders);

        // 遍历每个交易日
        for (Long timestamp : timestampList) {
            // 处理当天的订单
            List<Order> orderList = orderMap.get(timestamp);
            if (!CollectionUtils.isEmpty(orderList)) {
                for (Order order : orderList) {
                    Symbol symbol = order.getSymbol();
                    BigDecimal price = order.getPrice();
                    BigDecimal quantity = order.getQuantity();
                    BigDecimal fee = DecimalUtils.multiply(DecimalUtils.multiply(price, quantity), FEE);

                    if (order.getType() == BUY) {
                        currentBalance = DecimalUtils.subtract(currentBalance, DecimalUtils.add(DecimalUtils.multiply(price, quantity), fee));
                        currentPosition.merge(symbol, quantity, DecimalUtils::add);
                    } else if (order.getType() == SELL) {
                        currentBalance = DecimalUtils.add(currentBalance, DecimalUtils.subtract(DecimalUtils.multiply(price, quantity), fee));
                        currentPosition.merge(symbol, DecimalUtils.negate(quantity), DecimalUtils::add);
                    }
                }
            }

            // 计算当天的持仓市值
            BigDecimal assetOfPosition = calculatePositionAsset(currentPosition, klineMap, timestamp);
            // 更新当天的总资产
            assetMap.put(timestamp, DecimalUtils.add(assetOfPosition, currentBalance));
        }
        return assetMap;
    }

    // 抽取持仓市值计算逻辑
    private static BigDecimal calculatePositionAsset(Map<Symbol, BigDecimal> positions,
            Map<Symbol, Map<Long, Candle>> klineMap, long timestamp) {
        BigDecimal total = DecimalUtils.ZERO;
        for (Map.Entry<Symbol, BigDecimal> entry : positions.entrySet()) {
            Symbol symbol = entry.getKey();
            BigDecimal quantity = entry.getValue();
            Candle kline = CollectionUtils.get(klineMap, symbol, timestamp);
            if (kline == null) {
                throw new IllegalStateException("No kline data found for " + symbol + " at " + timestamp);
            }
            total = DecimalUtils.add(total, DecimalUtils.multiply(kline.getClose(), quantity));
        }
        return total;
    }
}
