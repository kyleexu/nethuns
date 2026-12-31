package com.gantenx.nethuns.engine.manager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.config.FeeMode;
import com.gantenx.nethuns.engine.config.TradingConfig;

class FeeCalculatorTest {

    @Test
    void calculateFeeDoesNotMutateTotalFees() {
        FeeCalculator calculator = new FeeCalculator(
                new TradingConfig(DecimalUtils.of(10000), FeeMode.RATE, DecimalUtils.of("0.001"), DecimalUtils.EPSILON));

        assertEquals(0, DecimalUtils.of("0.1").compareTo(calculator.calculateFee(DecimalUtils.ONE, DecimalUtils.of(100))));
        assertEquals(0, DecimalUtils.ZERO.compareTo(calculator.getTotalFees()));

        calculator.addFee(DecimalUtils.of("0.1"));
        calculator.addFee(DecimalUtils.of("0.2"));
        assertEquals(0, DecimalUtils.of("0.3").compareTo(calculator.getTotalFees()));
    }

    @Test
    void fixedFeeIsChargedOncePerTrade() {
        FeeCalculator calculator = new FeeCalculator(FeeMode.FIXED, DecimalUtils.of("2.5"));

        assertEquals(0, DecimalUtils.of("2.5").compareTo(calculator.calculateFee(DecimalUtils.of(3), DecimalUtils.of(100))));
        assertEquals(0, DecimalUtils.of("0.975").compareTo(calculator.calculateMaxQuantity(DecimalUtils.of(100), DecimalUtils.of(100))));
    }
}
