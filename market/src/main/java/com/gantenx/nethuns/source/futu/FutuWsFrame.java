package com.gantenx.nethuns.source.futu;

import java.util.List;

import lombok.Data;

@Data
public class FutuWsFrame {

    private String id;
    private String action;
    private FutuAuthData data;
    private List<String> quote;
    private List<FutuKlineWatch> kline;

}
