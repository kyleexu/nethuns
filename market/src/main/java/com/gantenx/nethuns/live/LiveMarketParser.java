package com.gantenx.nethuns.live;

import java.math.BigDecimal;
import com.gantenx.nethuns.market.QuoteSnapshot;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.enums.Symbol;
import com.gantenx.nethuns.commons.enums.SymbolRegistry;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.source.futu.FutuCandleConverter;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import lombok.Getter;

public final class LiveMarketParser {

    private LiveMarketParser() {}

    public static QuoteSnapshot binanceTicker(String json) {
        JsonObject data = payload(json);
        if (data == null) {
            return null;
        }
        String path = text(data, "s");
        Symbol symbol = symbolByPath(path);
        BigDecimal last = number(data, "c");
        if (symbol == null || last == null || !DecimalUtils.gt(last, DecimalUtils.ZERO)) {
            return null;
        }
        long ts = longValue(data, "E", System.currentTimeMillis());
        return new QuoteSnapshot(symbol.name(), symbol.getFrom().name(), last, number(data, "o"), number(data, "h"),
                number(data, "l"), number(data, "x"), ts, false);
    }

    public static CandleEvent binanceKline(String json) {
        JsonObject data = payload(json);
        if (data == null || !data.has("k") || !data.get("k").isJsonObject()) {
            return null;
        }
        JsonObject kline = data.getAsJsonObject("k");
        String path = text(kline, "s");
        if (path == null) {
            path = text(data, "s");
        }
        Symbol symbol = symbolByPath(path);
        Period period = periodFromBinance(text(kline, "i"));
        Long start = longObject(kline, "t");
        BigDecimal open = number(kline, "o");
        BigDecimal high = number(kline, "h");
        BigDecimal low = number(kline, "l");
        BigDecimal close = number(kline, "c");
        if (symbol == null || period == null || start == null || open == null || close == null) {
            return null;
        }
        Candle candle = new Candle(start, open, high == null ? open : high, low == null ? open : low, close,
                numberOrZero(kline, "v"));
        return new CandleEvent(symbol.name(), period.getDesc(), candle, boolValue(kline, "x"));
    }

    public static QuoteSnapshot futuQuote(String json) {
        JsonObject root = object(json);
        if (root == null || !"QUOTE".equals(text(root, "type"))) {
            return null;
        }
        Symbol symbol = symbolByPath(text(root, "symbol"));
        JsonObject data = root.has("data") && root.get("data").isJsonObject() ? root.getAsJsonObject("data") : null;
        BigDecimal last = data == null ? null : number(data, "last_price");
        if (symbol == null || last == null || !DecimalUtils.gt(last, DecimalUtils.ZERO)) {
            return null;
        }
        long ts = data != null && data.has("data_time_ms") ? longValue(data, "data_time_ms", System.currentTimeMillis())
                : longValue(root, "timestamp", System.currentTimeMillis());
        return new QuoteSnapshot(symbol.name(), symbol.getFrom().name(), last, number(data, "open_price"),
                number(data, "high_price"), number(data, "low_price"), number(data, "prev_close_price"), ts, false);
    }

    public static CandleEvent futuKline(String json) {
        JsonObject root = object(json);
        if (root == null || !"KLINE".equals(text(root, "type"))) {
            return null;
        }
        Symbol symbol = symbolByPath(text(root, "symbol"));
        JsonObject data = root.has("data") && root.get("data").isJsonObject() ? root.getAsJsonObject("data") : null;
        if (symbol == null || data == null || !data.has("kl_list") || !data.get("kl_list").isJsonArray()) {
            return null;
        }
        Period period = periodFromFutu(text(data, "period"));
        JsonArray list = data.getAsJsonArray("kl_list");
        if (period == null || list.size() == 0 || !list.get(list.size() - 1).isJsonObject()) {
            return null;
        }
        JsonObject bar = list.get(list.size() - 1).getAsJsonObject();
        Long timeMs = longObject(bar, "time_ms");
        BigDecimal open = number(bar, "open_price");
        BigDecimal close = number(bar, "close_price");
        if (timeMs == null || open == null || close == null) {
            return null;
        }
        long timestamp = FutuCandleConverter.isDailyOrAbove(period)
                ? DateUtils.getTimestamp(DateUtils.getDate(timeMs))
                : timeMs;
        BigDecimal high = number(bar, "high_price");
        BigDecimal low = number(bar, "low_price");
        Candle candle = new Candle(timestamp, open, high == null ? open : high, low == null ? open : low, close,
                numberOrZero(bar, "volume"));
        return new CandleEvent(symbol.name(), period.getDesc(), candle, false);
    }

    public static Symbol symbolByPath(String path) {
        if (path == null || path.trim().isEmpty()) {
            return null;
        }
        String raw = path.trim();
        return SymbolRegistry.findByPathOrName(raw);
    }

    public static Period periodFromBinance(String interval) {
        if (interval == null) {
            return null;
        }
        try {
            return Period.fromDesc(interval);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static Period periodFromFutu(String period) {
        if (period == null) {
            return null;
        }
        String raw = period.trim();
        if ("60m".equalsIgnoreCase(raw) || "1h".equalsIgnoreCase(raw)) {
            return Period.H_1;
        }
        if ("240m".equalsIgnoreCase(raw) || "4h".equalsIgnoreCase(raw)) {
            return Period.H_4;
        }
        if ("1D".equalsIgnoreCase(raw) || "1d".equalsIgnoreCase(raw)) {
            return Period.D_1;
        }
        if ("1W".equalsIgnoreCase(raw) || "1w".equalsIgnoreCase(raw)) {
            return Period.W_1;
        }
        if ("1M".equals(raw)) {
            return Period.MON_1;
        }
        try {
            return Period.fromDesc(raw);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    public static String futuPeriod(Period period) {
        if (period == Period.H_1) {
            return "60m";
        }
        if (period == Period.H_4) {
            return "240m";
        }
        if (period == Period.D_1) {
            return "1D";
        }
        if (period == Period.W_1) {
            return "1W";
        }
        if (period == Period.MON_1) {
            return "1M";
        }
        return period.getDesc();
    }

    private static JsonObject payload(String json) {
        JsonObject root = object(json);
        if (root == null) {
            return null;
        }
        if (root.has("data") && root.get("data").isJsonObject()) {
            return root.getAsJsonObject("data");
        }
        return root;
    }

    private static JsonObject object(String json) {
        if (json == null || json.trim().isEmpty()) {
            return null;
        }
        try {
            JsonElement element = new JsonParser().parse(json);
            return element != null && element.isJsonObject() ? element.getAsJsonObject() : null;
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static String text(JsonObject object, String field) {
        if (object == null || !object.has(field) || object.get(field).isJsonNull()) {
            return null;
        }
        return object.get(field).getAsString();
    }

    private static BigDecimal number(JsonObject object, String field) {
        if (object == null || !object.has(field) || object.get(field).isJsonNull()) {
            return null;
        }
        try {
            JsonElement element = object.get(field);
            if (element.isJsonPrimitive()) {
                JsonPrimitive primitive = element.getAsJsonPrimitive();
                return primitive.getAsBigDecimal();
            }
            return new BigDecimal(element.getAsString());
        } catch (RuntimeException e) {
            try {
                return new BigDecimal(object.get(field).getAsString());
            } catch (RuntimeException ignored) {
                return null;
            }
        }
    }

    private static BigDecimal numberOrZero(JsonObject object, String field) {
        BigDecimal value = number(object, field);
        return value == null ? DecimalUtils.ZERO : value;
    }

    private static Long longObject(JsonObject object, String field) {
        if (object == null || !object.has(field) || object.get(field).isJsonNull()) {
            return null;
        }
        try {
            return object.get(field).getAsLong();
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static long longValue(JsonObject object, String field, long fallback) {
        Long value = longObject(object, field);
        return value == null ? fallback : value;
    }

    private static boolean boolValue(JsonObject object, String field) {
        if (object == null || !object.has(field) || object.get(field).isJsonNull()) {
            return false;
        }
        try {
            return object.get(field).getAsBoolean();
        } catch (RuntimeException e) {
            return false;
        }
    }

    @Getter
    public static final class CandleEvent {
        private final String symbol;
        private final String period;
        private final Candle candle;
        private final boolean closed;

        public CandleEvent(String symbol, String period, Candle candle, boolean closed) {
            this.symbol = symbol;
            this.period = period;
            this.candle = candle;
            this.closed = closed;
        }
    }
}
