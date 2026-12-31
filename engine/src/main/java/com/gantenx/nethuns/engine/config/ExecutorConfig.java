package com.gantenx.nethuns.engine.config;

import java.math.BigDecimal;
import com.gantenx.nethuns.commons.enums.Proportion;
import com.gantenx.nethuns.commons.utils.DecimalUtils;

/**
 * 交易执行器配置
 * 定义交易执行的各种参数和策略配置
 */
public class ExecutorConfig {

    // 默认买入比例
    private Proportion defaultBuyProportion = Proportion.PROPORTION_OF_100;

    // 加仓比例。为空时沿用买入比例
    private Proportion defaultAddProportion;

    // 默认卖出比例
    private Proportion defaultSellProportion = Proportion.PROPORTION_OF_100;

    // 是否启用自动导出
    private boolean autoExport = true;

    // 导出文件前缀
    private String exportFilePrefix = "trade_result";

    // 是否导出回测报告
    private boolean generateChart = true;

    // 是否启用详细日志
    private boolean verboseLogging = false;

    // 最大交易次数限制（0表示无限制）
    private int maxTradeCount = 0;

    // 止损比例（0表示不启用止损）
    private BigDecimal stopLossPercentage = DecimalUtils.ZERO;

    // 止盈比例（0表示不启用止盈）
    private BigDecimal takeProfitPercentage = DecimalUtils.ZERO;

    // 仓位上限（持仓市值占权益的百分比）
    private BigDecimal maxPositionPercentage = DecimalUtils.HUNDRED;

    // 移动止损比例（0表示不启用）
    private BigDecimal trailStopPercentage = DecimalUtils.ZERO;

    /**
     * 默认配置构造器
     */
    public ExecutorConfig() {}

    // Getters and Setters

    public Proportion getDefaultBuyProportion() {
        return defaultBuyProportion;
    }

    public ExecutorConfig setDefaultBuyProportion(Proportion defaultBuyProportion) {
        this.defaultBuyProportion = defaultBuyProportion;
        return this;
    }

    public Proportion getDefaultAddProportion() {
        return defaultAddProportion == null ? defaultBuyProportion : defaultAddProportion;
    }

    public ExecutorConfig setDefaultAddProportion(Proportion defaultAddProportion) {
        this.defaultAddProportion = defaultAddProportion;
        return this;
    }

    public Proportion getDefaultSellProportion() {
        return defaultSellProportion;
    }

    public ExecutorConfig setDefaultSellProportion(Proportion defaultSellProportion) {
        this.defaultSellProportion = defaultSellProportion;
        return this;
    }

    public boolean isAutoExport() {
        return autoExport;
    }

    public ExecutorConfig setAutoExport(boolean autoExport) {
        this.autoExport = autoExport;
        return this;
    }

    public String getExportFilePrefix() {
        return exportFilePrefix;
    }

    public ExecutorConfig setExportFilePrefix(String exportFilePrefix) {
        this.exportFilePrefix = exportFilePrefix;
        return this;
    }

    public boolean isGenerateChart() {
        return generateChart;
    }

    public ExecutorConfig setGenerateChart(boolean generateChart) {
        this.generateChart = generateChart;
        return this;
    }

    public boolean isVerboseLogging() {
        return verboseLogging;
    }

    public ExecutorConfig setVerboseLogging(boolean verboseLogging) {
        this.verboseLogging = verboseLogging;
        return this;
    }

    public int getMaxTradeCount() {
        return maxTradeCount;
    }

    public ExecutorConfig setMaxTradeCount(int maxTradeCount) {
        this.maxTradeCount = maxTradeCount;
        return this;
    }

    public BigDecimal getStopLossPercentage() {
        return stopLossPercentage;
    }

    public ExecutorConfig setStopLossPercentage(BigDecimal stopLossPercentage) {
        this.stopLossPercentage = stopLossPercentage;
        return this;
    }

    public BigDecimal getTakeProfitPercentage() {
        return takeProfitPercentage;
    }

    public ExecutorConfig setTakeProfitPercentage(BigDecimal takeProfitPercentage) {
        this.takeProfitPercentage = takeProfitPercentage;
        return this;
    }

    public BigDecimal getMaxPositionPercentage() {
        return maxPositionPercentage;
    }

    public ExecutorConfig setMaxPositionPercentage(BigDecimal maxPositionPercentage) {
        this.maxPositionPercentage = maxPositionPercentage;
        return this;
    }

    public BigDecimal getTrailStopPercentage() {
        return trailStopPercentage;
    }

    public ExecutorConfig setTrailStopPercentage(BigDecimal trailStopPercentage) {
        this.trailStopPercentage = trailStopPercentage;
        return this;
    }

    /**
     * 创建默认配置
     */
    public static ExecutorConfig defaultConfig() {
        return new ExecutorConfig();
    }

    @Override
    public String toString() {
        return String.format(
                "ExecutorConfig{buyProportion=%s, sellProportion=%s, autoExport=%s, "
                        + "generateChart=%s, maxTrades=%d, stopLoss=%s%%, takeProfit=%s%%, "
                        + "maxPosition=%s%%, trailStop=%s%%}",
                defaultBuyProportion, defaultSellProportion, autoExport, generateChart, maxTradeCount,
                DecimalUtils.plain(stopLossPercentage), DecimalUtils.plain(takeProfitPercentage),
                DecimalUtils.plain(maxPositionPercentage), DecimalUtils.plain(trailStopPercentage));
    }
}
