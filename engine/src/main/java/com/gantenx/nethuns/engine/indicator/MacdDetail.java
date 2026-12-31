package com.gantenx.nethuns.engine.indicator;

import java.awt.Color;
import java.math.BigDecimal;
import lombok.Data;

@Data
public class MacdDetail {
    // MACD 主线
    private BigDecimal macdLine;
    // 信号线
    private BigDecimal signalLine;
    // 直方图高度
    private BigDecimal histogram;
    // 直方图颜色
    private Color histogramColor;
}
