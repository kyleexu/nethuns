package com.gantenx.nethuns.commons.enums;

public enum Currency {
    BTC("BTC", "btc"),
    USD("BTC", "btc"),
    QQQ("QQQ", "qqq"),
    TQQQ("TQQQ", "tqqq"),
    SQQQ("SQQQ", "sqqq"),
    SPY("SPY", "spy"),
    AAPL("AAPL", "aapl"),
    MSFT("MSFT", "msft"),
    NVDA("NVDA", "nvda"),
    TSLA("TSLA", "tsla"),
    AMZN("AMZN", "amzn"),
    GOOGL("GOOGL", "googl"),
    META("META", "meta"),
    HK00700("HK00700", "hk00700"),
    HK09988("HK09988", "hk09988"),
    HK03690("HK03690", "hk03690"),
    HK01810("HK01810", "hk01810"),
    HK00005("HK00005", "hk00005"),
    HK00941("HK00941", "hk00941"),
    HK01299("HK01299", "hk01299"),
    HK02318("HK02318", "hk02318"),
    HK02800("HK02800", "hk02800"),
    ETH("ETH", "eth"),
    DOGE("DOGE", "doge"),
    PEPE("PEPE", "pepe"),
    SOL("SOL", "sol"),
    BNB("BNB", "bnb"),
    XRP("XRP", "xrp"),
    ADA("ADA", "ada"),
    AVAX("AVAX", "avax"),
    LINK("LINK", "link"),
    DOT("DOT", "dot"),
    LTC("LTC", "ltc"),
    UNI("UNI", "uni"),
    ATOM("ATOM", "atom"),
    NEAR("NEAR", "near"),
    USDT("USDT", "usdt"),
    HKD("HKD", "hkd");

    private final String upperName;
    private final String lowerName;

    Currency(String upperName, String lowerName) {
        this.upperName = upperName;
        this.lowerName = lowerName;
    }

    public String getUpperName() {
        return upperName;
    }

    public String getLowerName() {
        return lowerName;
    }

    public Currency toCurrency(String currency) {
        for (Currency value : Currency.values()) {
            if (value.getUpperName().equals(currency)) {
                return value;
            }
        }
        throw new RuntimeException("Currency not found: " + currency);
    }
}
