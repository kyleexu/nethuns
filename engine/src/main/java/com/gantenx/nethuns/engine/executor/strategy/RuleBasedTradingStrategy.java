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
    public TradingDecision decide(AccountSnapshot account, Symbol symbol, long timestamp) {
        if (entryRule.isSatisfied(timestamp)) {
            if (account.getQuantity(symbol) > 0) {
                return TradingDecision.hold("Already holding position");
            }
            return TradingDecision.buy(config.getDefaultBuyProportion(), "Entry rule satisfied", 0.8);
        }

        if (exitRule.isSatisfied(timestamp)) {
            if (account.getQuantity(symbol) <= 0) {
                return TradingDecision.hold("No position to sell");
            }
            return TradingDecision.sell(config.getDefaultSellProportion(), "Exit rule satisfied", 0.8);
        }

        if (account.getQuantity(symbol) > 0) {
            TradingDecision stopDecision = checkStopLossAndTakeProfit(account, symbol);
            if (!stopDecision.isHold()) {
                return stopDecision;
            }
        }

        return TradingDecision.hold("No trading signal");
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
        return String.format("%s with entry rule and exit rule, stopLoss=%.2f%%, takeProfit=%.2f%%", name,
                config.getStopLossPercentage(), config.getTakeProfitPercentage());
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
