package com.gantenx.nethuns.source.futu;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import com.gantenx.nethuns.commons.enums.Period;
import com.gantenx.nethuns.commons.model.Candle;
import com.gantenx.nethuns.commons.utils.DateUtils;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import lombok.extern.slf4j.Slf4j;

@Slf4j
public class FutuService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final int MAX_PAGES = 50;
    private static final FutuClient CLIENT = new FutuClient();

    public static List<Candle> getKline(String symbol, Period period, long startTime, long endTime) {
        String start = DateUtils.getDate(startTime);
        String end = DateUtils.getDate(endTime);
        String startDate = toIsoDate(start);
        String endDate = toIsoDate(end);
        if (!FutuCandleConverter.isDailyOrAbove(period)) {
            // 分钟 K 线仅传日期时，end 当天 00:00 不含当日，因此把结束日往后推一天
            endDate = LocalDate.parse(endDate, DATE).plusDays(1).format(DATE);
        }

        List<Candle> candles = new ArrayList<>();
        Map<String, String> query = FutuClient.newQuery();
        query.put("start", startDate);
        query.put("end", endDate);
        query.put("ktype", String.valueOf(toKtype(period)));
        query.put("autype", String.valueOf(FutuConfig.getAutype()));

        for (int page = 0; page < MAX_PAGES; page++) {
            FutuKlineResponse response = CLIENT.getHistoryKline(symbol, query);
            FutuKlineResponse.Data data = response.getData();
            int precision = data == null || data.getVolumePrecision() == null ? 0 : data.getVolumePrecision();
            List<FutuKlineResponse.Bar> bars = data == null ? null : data.getKlineList();
            candles.addAll(FutuCandleConverter.toCandles(bars, period, precision));

            boolean hasMore = response.getPagination() != null && response.getPagination().hasMore();
            if (!hasMore) {
                break;
            }
            String pageToken = response.getPagination().getNextPageToken();
            Long nextTime = data == null ? null : data.getNextTime();
            query = FutuClient.newQuery();
            query.put("start", startDate);
            query.put("end", endDate);
            query.put("ktype", String.valueOf(toKtype(period)));
            query.put("autype", String.valueOf(FutuConfig.getAutype()));
            if (pageToken != null && !pageToken.isEmpty()) {
                query.put("page_token", pageToken);
            } else if (nextTime != null && nextTime > 0) {
                query.put("next_time", String.valueOf(nextTime));
            } else {
                break;
            }
            if (page == MAX_PAGES - 1) {
                throw new IllegalStateException("Futu history kline exceeded max pages for " + symbol);
            }
        }

        List<Candle> filtered = new ArrayList<>();
        Map<Long, Candle> unique = new LinkedHashMap<>();
        for (Candle candle : candles) {
            if (candle.getTimestamp() < startTime || candle.getTimestamp() > endTime) {
                continue;
            }
            unique.put(candle.getTimestamp(), candle);
        }
        filtered.addAll(unique.values());
        log.info("Fetched {} Futu klines for {} from {} to {}", filtered.size(), symbol, startDate, endDate);
        return filtered;
    }

    public static BigDecimal getLastPrice(String symbol) {
        FutuSnapshotResponse.Snapshot snapshot = getSnapshot(symbol);
        if (snapshot != null && snapshot.getLastPrice() != null
                && DecimalUtils.gt(snapshot.getLastPrice(), DecimalUtils.ZERO)) {
            log.info("Fetched Futu last price for {}: {}", symbol, snapshot.getLastPrice());
            return snapshot.getLastPrice();
        }
        return latestDailyClose(symbol);
    }

    public static FutuSnapshotResponse.Snapshot getSnapshot(String symbol) {
        try {
            FutuSnapshotResponse response = CLIENT.getSnapshot(Collections.singletonList(symbol));
            if (response.getData() != null && response.getData().getSnapshotList() != null) {
                for (FutuSnapshotResponse.Snapshot snapshot : response.getData().getSnapshotList()) {
                    if (snapshot != null && symbol.equals(snapshot.getCode())) {
                        return snapshot;
                    }
                }
            }
        } catch (RuntimeException e) {
            log.warn("Futu snapshot unavailable for {}: {}", symbol, e.getMessage());
        }
        return null;
    }

    private static BigDecimal latestDailyClose(String symbol) {
        long end = System.currentTimeMillis();
        long start = end - 15L * 24 * 3600 * 1000;
        List<Candle> candles = getKline(symbol, Period.D_1, start, end);
        if (candles.isEmpty()) {
            throw new IllegalStateException("No Futu quote available for " + symbol);
        }
        return candles.get(candles.size() - 1).getClose();
    }

    static int toKtype(Period period) {
        if (period == null || period == Period.D_1 || period == Period.CSV) {
            return 2;
        }
        if (period == Period.M_1) {
            return 1;
        }
        if (period == Period.M_15) {
            return 7;
        }
        if (period == Period.M_30) {
            return 8;
        }
        if (period == Period.H_1) {
            return 9;
        }
        if (period == Period.H_4) {
            return 15;
        }
        if (period == Period.W_1) {
            return 3;
        }
        if (period == Period.MON_1) {
            return 4;
        }
        throw new IllegalArgumentException("Unsupported Futu period: " + period);
    }

    private static String toIsoDate(String yyyymmdd) {
        return yyyymmdd.substring(0, 4) + "-" + yyyymmdd.substring(4, 6) + "-" + yyyymmdd.substring(6, 8);
    }
}
