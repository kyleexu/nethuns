package com.gantenx.nethuns.engine.broker;

import java.util.Collections;
import java.util.List;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.engine.model.Position;

/**
 * 策略可见的账户快照。回测和实盘都应提供同一组只读字段。
 */
public class AccountSnapshot {

    private final double balance;
    private final Symbol symbol;
    private final double quantity;
    private final double currentPrice;
    private final List<Position> positions;

    public AccountSnapshot(double balance, Symbol symbol, double quantity, double currentPrice,
            List<Position> positions) {
        this.balance = balance;
        this.symbol = symbol;
        this.quantity = quantity;
        this.currentPrice = currentPrice;
        this.positions = positions == null ? Collections.emptyList() : Collections.unmodifiableList(positions);
    }

    public double getBalance() {
        return balance;
    }

    public Symbol getSymbol() {
        return symbol;
    }

    public double getQuantity(Symbol requested) {
        if (requested == null || requested != symbol) {
            return 0.0;
        }
        return quantity;
    }

    public double getCurrentPrice(Symbol requested) {
        if (requested == null || requested != symbol) {
            throw new IllegalArgumentException("Snapshot does not contain price for " + requested);
        }
        return currentPrice;
    }

    public List<Position> getPositions(Symbol requested) {
        if (requested == null || requested != symbol) {
            return Collections.emptyList();
        }
        return positions;
    }
}
