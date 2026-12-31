package com.gantenx.nethuns.engine.executor.strategy;

import java.math.BigDecimal;
import com.gantenx.nethuns.commons.enums.Proportion;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.broker.AccountSnapshot;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.model.Position;
import com.gantenx.nethuns.engine.rule.Rule;

/**
 * 基于规则的交易策略实现
 * 使用买入规则和卖出规则来制定交易决策
 */
public class RuleBasedTradingStrategy implements TradingStrategy {

    private static final BigDecimal CONFIDENCE = DecimalUtils.of("0.8");

    private final String name;
    private final Rule entryRule;
    private final Rule exitRule;
    private final ExecutorConfig config;
    private BigDecimal peakPrice;

    public RuleBasedTradingStrategy(String name, Rule entryRule, Rule exitRule, ExecutorConfig config) {
        this.name = name;
        this.entryRule = entryRule;
        this.exitRule = exitRule;
        this.config = config;
    }

    public RuleBasedTradingStrategy(Rule entryRule, Rule exitRule, ExecutorConfig config) {
        this("RuleBasedStrategy", entryRule, exitRule, config);
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public void initialize(AccountSnapshot account, Symbol symbol) {
        peakPrice = DecimalUtils.ZERO;
    }

    @Override
    public void cleanup(AccountSnapshot account, Symbol symbol) {
        peakPrice = DecimalUtils.ZERO;
    }

    @Override
    public TradingDecision decide(AccountSnapshot account, Symbol symbol, long timestamp) {
        boolean holding = DecimalUtils.isPositive(account.getQuantity(symbol));
        if (!holding) {
            peakPrice = DecimalUtils.ZERO;
        } else {
            updatePeak(account.getCurrentPrice(symbol));
        }

        if (holding && exitRule.isSatisfied(timestamp)) {
            return TradingDecision.sell(config.getDefaultSellProportion(), "Exit rule satisfied", CONFIDENCE);
        }

        if (holding) {
            TradingDecision riskDecision = checkRiskExits(account, symbol);
            if (!riskDecision.isHold()) {
                return riskDecision;
            }
        }

        if (entryRule.isSatisfied(timestamp)) {
            return buyWithinCap(account, symbol, holding);
        }

        if (!holding && exitRule.isSatisfied(timestamp)) {
            return TradingDecision.hold("No position to sell");
        }

        return TradingDecision.hold("No trading signal");
    }

    private TradingDecision buyWithinCap(AccountSnapshot account, Symbol symbol, boolean holding) {
        BigDecimal price = account.getCurrentPrice(symbol);
        BigDecimal cash = account.getBalance();
        if (DecimalUtils.le(price, DecimalUtils.ZERO) || DecimalUtils.le(cash, DecimalUtils.ZERO)) {
            return TradingDecision.hold("No cash available to buy");
        }

        BigDecimal quantity = account.getQuantity(symbol);
        BigDecimal equity = DecimalUtils.add(cash, DecimalUtils.multiply(quantity, price));
        BigDecimal maxPositionPct = DecimalUtils.le(config.getMaxPositionPercentage(), DecimalUtils.ZERO) ? DecimalUtils.HUNDRED
                : config.getMaxPositionPercentage();
        BigDecimal room = DecimalUtils.subtract(DecimalUtils.divide(DecimalUtils.multiply(equity, maxPositionPct), DecimalUtils.HUNDRED),
                DecimalUtils.multiply(quantity, price));
        if (DecimalUtils.le(room, DecimalUtils.ZERO)) {
            return TradingDecision.hold("Position cap reached");
        }

        Proportion wanted = holding ? config.getDefaultAddProportion() : config.getDefaultBuyProportion();
        BigDecimal intended = DecimalUtils.divide(DecimalUtils.multiply(cash, DecimalUtils.of(wanted.getValue())), DecimalUtils.HUNDRED);
        BigDecimal spend = DecimalUtils.min(intended, room);
        int pct = DecimalUtils.multiply(DecimalUtils.divide(spend, cash), DecimalUtils.HUNDRED).intValue();
        Proportion actual = Proportion.getProportion(DecimalUtils.of(pct));
        if (actual.getValue() <= 0) {
            return TradingDecision.hold("Buy size below minimum proportion");
        }
        String reason = holding ? "Add-on entry rule satisfied" : "Entry rule satisfied";
        return TradingDecision.buy(actual, reason, CONFIDENCE);
    }

    private TradingDecision checkRiskExits(AccountSnapshot account, Symbol symbol) {
        BigDecimal currentPrice = account.getCurrentPrice(symbol);
        BigDecimal trailStop = config.getTrailStopPercentage();
        if (DecimalUtils.isPositive(trailStop) && DecimalUtils.isPositive(peakPrice) && DecimalUtils.isPositive(currentPrice)) {
            BigDecimal drawdownPct = DecimalUtils.percent(DecimalUtils.subtract(peakPrice, currentPrice), peakPrice);
            if (DecimalUtils.ge(drawdownPct, trailStop)) {
                return TradingDecision.sell(Proportion.PROPORTION_OF_100,
                        String.format("Trailing stop triggered: %s%%", DecimalUtils.plain(drawdownPct)), DecimalUtils.ONE);
            }
        }
        return checkStopLossAndTakeProfit(account, symbol);
    }

    private void updatePeak(BigDecimal currentPrice) {
        if (DecimalUtils.gt(currentPrice, peakPrice)) {
            peakPrice = currentPrice;
        }
    }

    private TradingDecision checkStopLossAndTakeProfit(AccountSnapshot account, Symbol symbol) {
        BigDecimal stopLoss = config.getStopLossPercentage();
        BigDecimal takeProfit = config.getTakeProfitPercentage();

        if (DecimalUtils.le(stopLoss, DecimalUtils.ZERO) && DecimalUtils.le(takeProfit, DecimalUtils.ZERO)) {
            return TradingDecision.hold("No stop loss/take profit configured");
        }

        BigDecimal quantity = account.getQuantity(symbol);
        if (DecimalUtils.le(quantity, DecimalUtils.ZERO)) {
            return TradingDecision.hold("No position to evaluate stop loss/take profit");
        }

        BigDecimal averageCost = Position.getAveragePrice(account.getPositions(symbol), Long.MAX_VALUE);
        if (DecimalUtils.le(averageCost, DecimalUtils.ZERO)) {
            return TradingDecision.hold("Unable to determine position cost");
        }

        BigDecimal currentPrice = account.getCurrentPrice(symbol);
        BigDecimal profitLossPercentage = DecimalUtils.percent(DecimalUtils.subtract(currentPrice, averageCost), averageCost);

        if (DecimalUtils.isPositive(stopLoss) && DecimalUtils.le(profitLossPercentage, DecimalUtils.negate(stopLoss))) {
            return TradingDecision.sell(Proportion.PROPORTION_OF_100,
                    String.format("Stop loss triggered: %s%%", DecimalUtils.plain(profitLossPercentage)), DecimalUtils.ONE);
        }

        if (DecimalUtils.isPositive(takeProfit) && DecimalUtils.ge(profitLossPercentage, takeProfit)) {
            return TradingDecision.sell(Proportion.PROPORTION_OF_100,
                    String.format("Take profit triggered: %s%%", DecimalUtils.plain(profitLossPercentage)), DecimalUtils.ONE);
        }

        return TradingDecision.hold("Within stop loss/take profit range");
    }

    @Override
    public String getDescription() {
        return String.format(
                "%s with entry rule and exit rule, stopLoss=%s%%, takeProfit=%s%%, trailStop=%s%%, maxPosition=%s%%",
                name, DecimalUtils.plain(config.getStopLossPercentage()), DecimalUtils.plain(config.getTakeProfitPercentage()),
                DecimalUtils.plain(config.getTrailStopPercentage()), DecimalUtils.plain(config.getMaxPositionPercentage()));
    }

    public Rule getEntryRule() {
        return entryRule;
    }

    public Rule getExitRule() {
        return exitRule;
    }

    public ExecutorConfig getConfig() {
        return config;
    }
}
