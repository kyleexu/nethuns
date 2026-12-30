package com.gantenx.nethuns.commons.constant;


import com.google.common.base.Joiner;

public class Constants {
    public static final String BINANCE_URL = "https://api.binance.com";
    public static final String FUTU_URL = "https://webapi.futunn.com";
    public static final String TRADE_DETAIL = "trade-detail";
    public static final String ORDER_LIST = "order-list";
    public static final String RECORD_LIST = "record-list";
    public static final String LONG_HOLDING_PROFIT_RATE = "long-holding-profit-rate";
    public static final String RESULT = "result";
    public static final String LINES = "lines";
    public static final int RSI_PERIOD = 6;
    public static final double EPSILON = 1e-6;
    public static final double INITIAL_BALANCE = 10000;
    public final static double FEE = 0.001;
    public static final Joiner joiner = Joiner.on("/");
}
