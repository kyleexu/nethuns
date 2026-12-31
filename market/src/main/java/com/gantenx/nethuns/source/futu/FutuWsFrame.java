package com.gantenx.nethuns.source.futu;

import java.util.List;

public class FutuWsFrame {

    private String id;
    private String action;
    private FutuAuthData data;
    private List<String> quote;
    private List<FutuKlineWatch> kline;

    public String getId() {
        return id;
    }

    public void setId(String id) {
        this.id = id;
    }

    public String getAction() {
        return action;
    }

    public void setAction(String action) {
        this.action = action;
    }

    public FutuAuthData getData() {
        return data;
    }

    public void setData(FutuAuthData data) {
        this.data = data;
    }

    public List<String> getQuote() {
        return quote;
    }

    public void setQuote(List<String> quote) {
        this.quote = quote;
    }

    public List<FutuKlineWatch> getKline() {
        return kline;
    }

    public void setKline(List<FutuKlineWatch> kline) {
        this.kline = kline;
    }
}
