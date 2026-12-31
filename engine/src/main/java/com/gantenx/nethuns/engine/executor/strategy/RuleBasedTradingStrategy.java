package com.gantenx.nethuns.engine.executor.strategy;

import com.gantenx.nethuns.commons.enums.Proportion;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.engine.broker.AccountSnapshot;
import com.gantenx.nethuns.engine.config.ExecutorConfig;
import com.gantenx.nethuns.engine.model.Position;
import com.gantenx.nethuns.engine.rule.Rule;

/**
 * 基于规则的交易策略实现
 * 使用买入规则和卖出规则来制定交易决策
 */
public class RuleBasedTradingStrategy implements TradingStrategy {

    private final String name;
    private final Rule entryRule;
    private final Rule exitRule;
    private final ExecutorConfig config;
    private double peakPrice;

    public RuleBasedTradingStrategy(String name, Rule entryRule, Rule exitRule, ExecutorConfig config) {
        this.name = name;
        this.entryRule = entryRule;
        this.exitRule = exitRule;
        this.config = config;
    }

    public RuleBasedTradingStrategy(Rule entryRule, Rule exitRule, ExecutorConfig config) {
        this("RuleBasedStrategy", entryRule, exitRule, config);
    }

    public RuleBasedTradingStrategy(Rule entryRule, Rule exitRule) {
        this("RuleBasedStrategy", entryRule, exitRule, ExecutorConfig.defaultConfig());
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public void initialize(AccountSnapshot account, Symbol symbol) {
        peakPrice = 0.0;
    }

    @Override
    public void cleanup(AccountSnapshot account, Symbol symbol) {
        peakPrice = 0.0;
    }

    @Override
    public TradingDecision decide(AccountSnapshot account, Symbol symbol, long timestamp) {
        boolean holding = account.getQuantity(symbol) > 0;
        if (!holding) {
            peakPrice = 0.0;
        } else {
            updatePeak(account.getCurrentPrice(symbol));
        }

        if (holding && exitRule.isSatisfied(timestamp)) {
            return TradingDecision.sell(config.getDefaultSellProportion(), "Exit rule satisfied", 0.8);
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
        double price = account.getCurrentPrice(symbol);
        double cash = account.getBalance();
        if (price <= 0 || cash <= 0) {
            return TradingDecision.hold("No cash available to buy");
        }

        double quantity = account.getQuantity(symbol);
        double equity = cash + quantity * price;
        double maxPositionPct = config.getMaxPositionPercentage() <= 0 ? 100.0 : config.getMaxPositionPercentage();
        double room = equity * maxPositionPct / 100.0 - quantity * price;
        if (room <= 0) {
            return TradingDecision.hold("Position cap reached");
        }

        Proportion wanted = holding ? config.getDefaultAddProportion() : config.getDefaultBuyProportion();
        double intended = cash * wanted.getValue() / 100.0;
        double spend = Math.min(intended, room);
        int pct = (int) Math.floor(spend / cash * 100.0);
        Proportion actual = Proportion.getProportion(pct);
        if (actual.getValue() <= 0) {
            return TradingDecision.hold("Buy size below minimum proportion");
        }
        String reason = holding ? "Add-on entry rule satisfied" : "Entry rule satisfied";
        return TradingDecision.buy(actual, reason, 0.8);
    }

    private TradingDecision checkRiskExits(AccountSnapshot account, Symbol symbol) {
        double currentPrice = account.getCurrentPrice(symbol);
        double trailStop = config.getTrailStopPercentage();
        if (trailStop > 0 && peakPrice > 0 && currentPrice > 0) {
            double drawdownPct = (peakPrice - currentPrice) / peakPrice * 100.0;
            if (drawdownPct >= trailStop) {
                return TradingDecision.sell(Proportion.PROPORTION_OF_100,
                        String.format("Trailing stop triggered: %.2f%%", drawdownPct), 1.0);
            }
        }
        return checkStopLossAndTakeProfit(account, symbol);
    }

    private void updatePeak(double currentPrice) {
        if (currentPrice > peakPrice) {
            peakPrice = currentPrice;
        }
    }

    private TradingDecision checkStopLossAndTakeProfit(AccountSnapshot account, Symbol symbol) {
        double stopLoss = config.getStopLossPercentage();
        double takeProfit = config.getTakeProfitPercentage();

        if (stopLoss <= 0 && takeProfit <= 0) {
            return TradingDecision.hold("No stop loss/take profit configured");
        }

        double quantity = account.getQuantity(symbol);
        if (quantity <= 0) {
            return TradingDecision.hold("No position to evaluate stop loss/take profit");
        }

        double averageCost = Position.getAveragePrice(account.getPositions(symbol), Long.MAX_VALUE);
        if (averageCost <= 0) {
            return TradingDecision.hold("Unable to determine position cost");
        }

        double currentPrice = account.getCurrentPrice(symbol);
        double profitLossPercentage = ((currentPrice - averageCost) / averageCost) * 100;

        if (stopLoss > 0 && profitLossPercentage <= -stopLoss) {
            return TradingDecision.sell(Proportion.PROPORTION_OF_100,
                    String.format("Stop loss triggered: %.2f%%", profitLossPercentage), 1.0);
        }

        if (takeProfit > 0 && profitLossPercentage >= takeProfit) {
            return TradingDecision.sell(Proportion.PROPORTION_OF_100,
                    String.format("Take profit triggered: %.2f%%", profitLossPercentage), 1.0);
        }

        return TradingDecision.hold("Within stop loss/take profit range");
    }

    @Override
    public String getDescription() {
        return String.format(
                "%s with entry rule and exit rule, stopLoss=%.2f%%, takeProfit=%.2f%%, trailStop=%.2f%%, maxPosition=%.2f%%",
                name, config.getStopLossPercentage(), config.getTakeProfitPercentage(), config.getTrailStopPercentage(),
                config.getMaxPositionPercentage());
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
