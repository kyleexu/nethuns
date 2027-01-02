package com.gantenx.nethuns.engine.manager;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.config.FeeMode;
import com.gantenx.nethuns.engine.config.TradingConfig;

class FeeCalculatorTest {

    @Test
    void rateAndFixedFeesStayIndependentOfRunningTotal() {
        FeeCalculator rate = new FeeCalculator(
                new TradingConfig(DecimalUtils.of(10000), FeeMode.RATE, DecimalUtils.of("0.001"), DecimalUtils.EPSILON));
        assertEquals(0, DecimalUtils.of("0.1").compareTo(rate.calculateFee(DecimalUtils.ONE, DecimalUtils.of(100))));
        assertEquals(0, DecimalUtils.ZERO.compareTo(rate.getTotalFees()));
        rate.addFee(DecimalUtils.of("0.1"));
        rate.addFee(DecimalUtils.of("0.2"));
        assertEquals(0, DecimalUtils.of("0.3").compareTo(rate.getTotalFees()));

        FeeCalculator fixed = new FeeCalculator(FeeMode.FIXED, DecimalUtils.of("2.5"));
        assertEquals(0, DecimalUtils.of("2.5").compareTo(fixed.calculateFee(DecimalUtils.of(3), DecimalUtils.of(100))));
        assertEquals(0, DecimalUtils.of("0.975").compareTo(fixed.calculateMaxQuantity(DecimalUtils.of(100), DecimalUtils.of(100))));
    }
}
