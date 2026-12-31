package com.gantenx.nethuns.engine.manager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;

class FeeCalculatorTest {

    @Test
    void calculateMethodsDoNotMutateTotalFees() {
        FeeCalculator calculator = new FeeCalculator(0.001);

        assertEquals(100.1, calculator.calculateTotalCost(1.0, 100.0), 1e-9);
        assertEquals(99.9, calculator.calculateRevenue(1.0, 100.0), 1e-9);
        assertEquals(0.1, calculator.calculateFee(1.0, 100.0), 1e-9);
        assertEquals(0.0, calculator.getTotalFees(), 1e-9);

        calculator.addFee(0.1);
        calculator.addFee(0.2);
        assertEquals(0.3, calculator.getTotalFees(), 1e-9);
    }

    @Test
    void fixedFeeIsChargedOncePerTrade() {
        FeeCalculator calculator = new FeeCalculator(com.gantenx.nethuns.engine.config.FeeMode.FIXED, 2.5);

        assertEquals(2.5, calculator.calculateFee(3.0, 100.0), 1e-9);
        assertEquals(102.5, calculator.calculateTotalCost(1.0, 100.0), 1e-9);
        assertEquals(97.5, calculator.calculateRevenue(1.0, 100.0), 1e-9);
        assertEquals(0.975, calculator.calculateMaxQuantity(100.0, 100.0), 1e-9);
    }
}
