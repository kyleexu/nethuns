package com.gantenx.nethuns.engine.manager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.utils.Decimal;
import com.gantenx.nethuns.engine.config.FeeMode;
import com.gantenx.nethuns.engine.config.TradingConfig;

class FeeCalculatorTest {

    @Test
    void calculateFeeDoesNotMutateTotalFees() {
        FeeCalculator calculator = new FeeCalculator(
                new TradingConfig(Decimal.of(10000), FeeMode.RATE, Decimal.of("0.001"), Decimal.EPSILON));

        assertEquals(0, Decimal.of("0.1").compareTo(calculator.calculateFee(Decimal.ONE, Decimal.of(100))));
        assertEquals(0, Decimal.ZERO.compareTo(calculator.getTotalFees()));

        calculator.addFee(Decimal.of("0.1"));
        calculator.addFee(Decimal.of("0.2"));
        assertEquals(0, Decimal.of("0.3").compareTo(calculator.getTotalFees()));
    }

    @Test
    void fixedFeeIsChargedOncePerTrade() {
        FeeCalculator calculator = new FeeCalculator(FeeMode.FIXED, Decimal.of("2.5"));

        assertEquals(0, Decimal.of("2.5").compareTo(calculator.calculateFee(Decimal.of(3), Decimal.of(100))));
        assertEquals(0, Decimal.of("0.975").compareTo(calculator.calculateMaxQuantity(Decimal.of(100), Decimal.of(100))));
    }
}
