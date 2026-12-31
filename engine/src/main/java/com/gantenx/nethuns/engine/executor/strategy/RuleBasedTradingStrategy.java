package com.gantenx.nethuns.engine.executor.strategy;

import java.math.BigDecimal;
import com.gantenx.nethuns.commons.enums.Proportion;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.utils.Decimal;
import com.gantenx.nethuns.engine.broker.AccountSnapshot;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.model.Position;
import com.gantenx.nethuns.engine.rule.Rule;

/**
 * 基于规则的交易策略实现
 * 使用买入规则和卖出规则来制定交易决策
 */
public class RuleBasedTradingStrategy implements TradingStrategy {

    private static final BigDecimal CONFIDENCE = Decimal.of("0.8");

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
        peakPrice = Decimal.ZERO;
    }

    @Override
    public void cleanup(AccountSnapshot account, Symbol symbol) {
        peakPrice = Decimal.ZERO;
    }

    @Override
    public TradingDecision decide(AccountSnapshot account, Symbol symbol, long timestamp) {
        boolean holding = Decimal.isPositive(account.getQuantity(symbol));
        if (!holding) {
            peakPrice = Decimal.ZERO;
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
        if (Decimal.le(price, Decimal.ZERO) || Decimal.le(cash, Decimal.ZERO)) {
            return TradingDecision.hold("No cash available to buy");
        }

        BigDecimal quantity = account.getQuantity(symbol);
        BigDecimal equity = Decimal.add(cash, Decimal.multiply(quantity, price));
        BigDecimal maxPositionPct = Decimal.le(config.getMaxPositionPercentage(), Decimal.ZERO) ? Decimal.HUNDRED
                : config.getMaxPositionPercentage();
        BigDecimal room = Decimal.subtract(Decimal.divide(Decimal.multiply(equity, maxPositionPct), Decimal.HUNDRED),
                Decimal.multiply(quantity, price));
        if (Decimal.le(room, Decimal.ZERO)) {
            return TradingDecision.hold("Position cap reached");
        }

        Proportion wanted = holding ? config.getDefaultAddProportion() : config.getDefaultBuyProportion();
        BigDecimal intended = Decimal.divide(Decimal.multiply(cash, Decimal.of(wanted.getValue())), Decimal.HUNDRED);
        BigDecimal spend = Decimal.min(intended, room);
        int pct = Decimal.multiply(Decimal.divide(spend, cash), Decimal.HUNDRED).intValue();
        Proportion actual = Proportion.getProportion(Decimal.of(pct));
        if (actual.getValue() <= 0) {
            return TradingDecision.hold("Buy size below minimum proportion");
        }
        String reason = holding ? "Add-on entry rule satisfied" : "Entry rule satisfied";
        return TradingDecision.buy(actual, reason, CONFIDENCE);
    }

    private TradingDecision checkRiskExits(AccountSnapshot account, Symbol symbol) {
        BigDecimal currentPrice = account.getCurrentPrice(symbol);
        BigDecimal trailStop = config.getTrailStopPercentage();
        if (Decimal.isPositive(trailStop) && Decimal.isPositive(peakPrice) && Decimal.isPositive(currentPrice)) {
            BigDecimal drawdownPct = Decimal.percent(Decimal.subtract(peakPrice, currentPrice), peakPrice);
            if (Decimal.ge(drawdownPct, trailStop)) {
                return TradingDecision.sell(Proportion.PROPORTION_OF_100,
                        String.format("Trailing stop triggered: %s%%", Decimal.plain(drawdownPct)), Decimal.ONE);
            }
        }
        return checkStopLossAndTakeProfit(account, symbol);
    }

    private void updatePeak(BigDecimal currentPrice) {
        if (Decimal.gt(currentPrice, peakPrice)) {
            peakPrice = currentPrice;
        }
    }

    private TradingDecision checkStopLossAndTakeProfit(AccountSnapshot account, Symbol symbol) {
        BigDecimal stopLoss = config.getStopLossPercentage();
        BigDecimal takeProfit = config.getTakeProfitPercentage();

        if (Decimal.le(stopLoss, Decimal.ZERO) && Decimal.le(takeProfit, Decimal.ZERO)) {
            return TradingDecision.hold("No stop loss/take profit configured");
        }

        BigDecimal quantity = account.getQuantity(symbol);
        if (Decimal.le(quantity, Decimal.ZERO)) {
            return TradingDecision.hold("No position to evaluate stop loss/take profit");
        }

        BigDecimal averageCost = Position.getAveragePrice(account.getPositions(symbol), Long.MAX_VALUE);
        if (Decimal.le(averageCost, Decimal.ZERO)) {
            return TradingDecision.hold("Unable to determine position cost");
        }

        BigDecimal currentPrice = account.getCurrentPrice(symbol);
        BigDecimal profitLossPercentage = Decimal.percent(Decimal.subtract(currentPrice, averageCost), averageCost);

        if (Decimal.isPositive(stopLoss) && Decimal.le(profitLossPercentage, Decimal.negate(stopLoss))) {
            return TradingDecision.sell(Proportion.PROPORTION_OF_100,
                    String.format("Stop loss triggered: %s%%", Decimal.plain(profitLossPercentage)), Decimal.ONE);
        }

        if (Decimal.isPositive(takeProfit) && Decimal.ge(profitLossPercentage, takeProfit)) {
            return TradingDecision.sell(Proportion.PROPORTION_OF_100,
                    String.format("Take profit triggered: %s%%", Decimal.plain(profitLossPercentage)), Decimal.ONE);
        }

        return TradingDecision.hold("Within stop loss/take profit range");
    }

    @Override
    public String getDescription() {
        return String.format(
                "%s with entry rule and exit rule, stopLoss=%s%%, takeProfit=%s%%, trailStop=%s%%, maxPosition=%s%%",
                name, Decimal.plain(config.getStopLossPercentage()), Decimal.plain(config.getTakeProfitPercentage()),
                Decimal.plain(config.getTrailStopPercentage()), Decimal.plain(config.getMaxPositionPercentage()));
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
