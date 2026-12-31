package com.gantenx.nethuns.converter;


import java.util.ArrayList;
import java.util.List;
import com.gantenx.nethuns.commons.model.Candle;


public class CandleConverter {

    // 将 K 线数据转换为 KlineModel 对象
    public static List<Candle> kline(List<List<Object>> klinesData) {
        List<Candle> klines = new ArrayList<>();
        for (List<Object> kline : klinesData) {
            Candle model = new Candle((long) ((double) kline.get(0)));
            model.setOpen(Double.parseDouble((String) kline.get(1)));
            model.setHigh(Double.parseDouble((String) kline.get(2)));
            model.setLow(Double.parseDouble((String) kline.get(3)));
            model.setClose(Double.parseDouble((String) kline.get(4)));
            model.setVolume(Double.parseDouble((String) kline.get(5)));
            klines.add(model);
        }
        return klines;
    }

    public static <T> T nonOperation(T t) {
        return t;
    }
}
