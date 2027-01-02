package com.gantenx.nethuns.symbol.service;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

/** Default Chinese display names for seeded listings; applied once when {@code display_name} is empty. */
final class SymbolDisplayNames {

    private static final Map<String, String> DEFAULTS;

    static {
        Map<String, String> map = new HashMap<String, String>();
        map.put("QQQ", "纳指100");
        map.put("TQQQ", "三倍做多纳指");
        map.put("SQQQ", "三倍做空纳指");
        map.put("SPY", "标普500");
        map.put("AAPL", "苹果");
        map.put("MSFT", "微软");
        map.put("NVDA", "英伟达");
        map.put("TSLA", "特斯拉");
        map.put("AMZN", "亚马逊");
        map.put("GOOGL", "谷歌");
        map.put("META", "Meta");
        map.put("700.HK", "腾讯控股");
        map.put("9988.HK", "阿里巴巴");
        map.put("3690.HK", "美团");
        map.put("1810.HK", "小米集团");
        map.put("005.HK", "汇丰控股");
        map.put("941.HK", "中国移动");
        map.put("1299.HK", "友邦保险");
        map.put("2318.HK", "中国平安");
        map.put("2800.HK", "盈富基金");
        map.put("BTCUSDT", "比特币");
        map.put("ETHUSDT", "以太坊");
        map.put("BNBUSDT", "币安币");
        map.put("SOLUSDT", "索拉纳");
        map.put("XRPUSDT", "瑞波币");
        map.put("ADAUSDT", "艾达币");
        map.put("DOGEUSDT", "狗狗币");
        map.put("DOTUSDT", "波卡");
        map.put("LINKUSDT", "链环");
        map.put("LTCUSDT", "莱特币");
        map.put("AVAXUSDT", "雪崩");
        map.put("ATOMUSDT", "宇宙币");
        map.put("UNIUSDT", "Uniswap");
        map.put("NEARUSDT", "NEAR");
        map.put("PEPEUSDT", "佩佩币");
        DEFAULTS = Collections.unmodifiableMap(map);
    }

    private SymbolDisplayNames() {}

    static String defaultFor(String symbol) {
        if (symbol == null) {
            return null;
        }
        return DEFAULTS.get(symbol);
    }
}