package com.gantenx.nethuns.engine.broker;

import java.math.BigDecimal;
import java.util.List;
import com.gantenx.nethuns.commons.enums.Proportion;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.engine.model.Order;
import com.gantenx.nethuns.engine.model.Position;
import com.gantenx.nethuns.engine.model.Trade;
import com.gantenx.nethuns.engine.model.TradeRecord;

/**
 * 执行接口。策略只产生意图，成交由具体 Broker 完成。
 */
public interface Broker {

    /**
     * 推进到一根新的行情 bar。
     */
    long advance(Symbol symbol, Candle candle);

    AccountSnapshot snapshot(Symbol symbol);

    void buy(Symbol symbol, Proportion proportion);

    void sell(Symbol symbol, Proportion proportion);

    BigDecimal getBalance();

    BigDecimal currentQuantity(Symbol symbol);

    List<Position> currentPositions(Symbol symbol);

    List<Order> currentOrders();

    List<Trade> currentTrades();

    BigDecimal getTotalFees();

    /**
     * 停止运行：按停止价估值，不平仓，返回运行结果。
     */
    TradeRecord stop(Symbol symbol);

    /**
     * 清仓并导出。生产停止路径不再调用；账本测试仍可用。
     */
    TradeRecord exit();
}
