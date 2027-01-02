package com.gantenx.nethuns.source.binance.model;

import java.util.List;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AccountInfo {

    private int makerCommission;
    private int takerCommission;
    private int buyerCommission;
    private int sellerCommission;
    private CommissionRates commissionRates;
    private boolean canTrade;
    private boolean canWithdraw;
    private boolean canDeposit;
    private boolean brokered;
    private boolean requireSelfTradePrevention;
    private boolean preventSor;
    private long updateTime;
    private String accountType;
    private List<Balance> balances;
    private List<String> permissions;
    private long uid;

    // Inner classes for CommissionRates and Balance

    @Getter
    @Setter
    public static class CommissionRates {
        private String maker;
        private String taker;
        private String buyer;
        private String seller;

    }

    @Getter
    @Setter
    public static class Balance {
        private String asset;
        private String free;
        private String locked;

    }
}
