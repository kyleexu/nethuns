package com.gantenx.nethuns.engine.broker;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.model.Position;

/**
 * 策略可见的账户快照。回测和实盘都应提供同一组只读字段。
 */
public class AccountSnapshot {

    private final BigDecimal balance;
    private final Symbol symbol;
    private final BigDecimal quantity;
    private final BigDecimal currentPrice;
    private final List<Position> positions;

    public AccountSnapshot(BigDecimal balance, Symbol symbol, BigDecimal quantity, BigDecimal currentPrice,
            List<Position> positions) {
        this.balance = balance;
        this.symbol = symbol;
        this.quantity = quantity;
        this.currentPrice = currentPrice;
        this.positions = positions == null ? Collections.emptyList() : Collections.unmodifiableList(positions);
    }

    public BigDecimal getBalance() {
        return balance;
    }

    public Symbol getSymbol() {
        return symbol;
    }

    public BigDecimal getQuantity(Symbol requested) {
        if (requested == null || requested != symbol) {
            return DecimalUtils.ZERO;
        }
        return quantity;
    }

    public BigDecimal getCurrentPrice(Symbol requested) {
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
