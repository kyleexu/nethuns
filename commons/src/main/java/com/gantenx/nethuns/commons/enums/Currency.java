package com.gantenx.nethuns.commons.enums;

public enum Currency {
    BTC("BTC"),
    USD("BTC"),
    QQQ("QQQ"),
    TQQQ("TQQQ"),
    SQQQ("SQQQ"),
    SPY("SPY"),
    AAPL("AAPL"),
    MSFT("MSFT"),
    NVDA("NVDA"),
    TSLA("TSLA"),
    AMZN("AMZN"),
    GOOGL("GOOGL"),
    META("META"),
    HK00700("HK00700"),
    HK09988("HK09988"),
    HK03690("HK03690"),
    HK01810("HK01810"),
    HK00005("HK00005"),
    HK00941("HK00941"),
    HK01299("HK01299"),
    HK02318("HK02318"),
    HK02800("HK02800"),
    ETH("ETH"),
    DOGE("DOGE"),
    PEPE("PEPE"),
    SOL("SOL"),
    BNB("BNB"),
    XRP("XRP"),
    ADA("ADA"),
    AVAX("AVAX"),
    LINK("LINK"),
    DOT("DOT"),
    LTC("LTC"),
    UNI("UNI"),
    ATOM("ATOM"),
    NEAR("NEAR"),
    USDT("USDT"),
    HKD("HKD");

    private final String upperName;

    Currency(String upperName) {
        this.upperName = upperName;
    }

    public String getUpperName() {
        return upperName;
    }
}
