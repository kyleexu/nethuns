package com.gantenx.nethuns.commons.utils;

import com.gantenx.nethuns.commons.model.Time;

import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;
import com.gantenx.nethuns.commons.utils.DecimalUtils;


public class CollectionUtils {

    public static <T extends Time> Map<Long, T> toTimeMap(List<T> dataList) {
        return dataList.stream().collect(Collectors.toMap(Time::getTimestamp, t -> t));
    }

    public static <T extends Time> Map<Long, List<T>> toListMap(List<T> dataList) {
        return dataList.stream().collect(Collectors.groupingBy(Time::getTimestamp,
                                                            Collectors.mapping(t -> t, Collectors.toList())));
    }

    public static BigDecimal getMaxValue(Map<Long, BigDecimal> map) {
        if (map.isEmpty()) {
            return DecimalUtils.HUNDRED;
        }
        return Collections.max(map.values());
    }

    public static <T,V> T get(Map<V, Map<Long, T>> map, V symbol, long timestamp) {
        Map<Long, T> dataMap = map.get(symbol);
        if (Objects.nonNull(dataMap)) {
            return dataMap.get(timestamp);
        }
        return null;
    }

    public static BigDecimal getMinValue(Map<Long, BigDecimal> map) {
        if (map.isEmpty()) {
            return DecimalUtils.ZERO;
        }
        return Collections.min(map.values());
    }

    public static <T> boolean isEmpty(Collection<T> collection) {
        if (Objects.isNull(collection)) {
            return true;
        }
        return collection.isEmpty();
    }

    public static <T> List<Long> getTimestamps(Map<Long, T> klineMap) {
        List<Long> list = new ArrayList<>(klineMap.keySet());
        Collections.sort(list);
        return list;
    }
}
