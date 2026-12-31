package com.gantenx.nethuns.engine.indicator;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.Map;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.indicator.base.AbstractIndicator;
import com.gantenx.nethuns.engine.indicator.base.Indicator;

public class CrossIndicator extends AbstractIndicator<Boolean> {

    private final Indicator<BigDecimal> up;
    private final Indicator<BigDecimal> low;

    public CrossIndicator(Indicator<BigDecimal> up, Indicator<BigDecimal> low) {
        super(up.getKlineMap());
        this.low = low;
        this.up = up;
        super.resultMap = this.calculate();
    }

    @Override
    public void refresh() {
        up.refresh();
        low.refresh();
        super.refresh();
    }

    /**
     * up 线从上而下穿越 low 线的时刻，返回 true
     */
    @Override
    protected Map<Long, Boolean> calculate() {
        Map<Long, Boolean> resultMap = new HashMap<>();

        // 用于跟踪上一个时间点的差值
        BigDecimal previousDelta = null;

        for (Long timestamp : super.getTimestamps()) {
            // 获取上轨和下轨的值
            BigDecimal upValue = up.getValue(timestamp);
            BigDecimal lowValue = low.getValue(timestamp);

            // 如果值为空，直接标记为 false，并重置状态
            if (upValue == null || lowValue == null) {
                resultMap.put(timestamp, false);
                previousDelta = null;
                continue;
            }

            // 当前差值
            BigDecimal delta = DecimalUtils.subtract(upValue, lowValue);

            if (DecimalUtils.isPositive(delta)) {
                // 上轨大于下轨，无交叉
                resultMap.put(timestamp, false);
            } else {
                // 检查是否从正变为负，判断是否发生交叉
                boolean isCrossed = previousDelta == null || DecimalUtils.isPositive(previousDelta);
                resultMap.put(timestamp, isCrossed);
            }

            // 更新 previousDelta
            previousDelta = delta;
        }

        return resultMap;
    }

    public Indicator<BigDecimal> getLow() {
        return low;
    }

    public Indicator<BigDecimal> getUp() {
        return up;
    }

    @Override
    public String toString() {
        return super.getClass().getSimpleName() + " " + low + " " + up;
    }
}
