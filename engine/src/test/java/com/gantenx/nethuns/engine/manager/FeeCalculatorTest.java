package com.gantenx.nethuns.engine.manager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.engine.config.FeeMode;
import com.gantenx.nethuns.engine.config.TradingConfig;

class FeeCalculatorTest {

    @Test
    void calculateFeeDoesNotMutateTotalFees() {
        FeeCalculator calculator = new FeeCalculator(new TradingConfig(10000, FeeMode.RATE, 0.001, 1e-6));

        assertEquals(0.1, calculator.calculateFee(1.0, 100.0), 1e-9);
        assertEquals(0.0, calculator.getTotalFees(), 1e-9);

        calculator.addFee(0.1);
        calculator.addFee(0.2);
        assertEquals(0.3, calculator.getTotalFees(), 1e-9);
    }

    @Test
    void fixedFeeIsChargedOncePerTrade() {
        FeeCalculator calculator = new FeeCalculator(FeeMode.FIXED, 2.5);

        assertEquals(2.5, calculator.calculateFee(3.0, 100.0), 1e-9);
        assertEquals(0.975, calculator.calculateMaxQuantity(100.0, 100.0), 1e-9);
    }
}
