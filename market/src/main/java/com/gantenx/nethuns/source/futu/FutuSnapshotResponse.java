package com.gantenx.nethuns.source.futu;

import java.math.BigDecimal;
import java.util.List;
import com.google.gson.annotations.SerializedName;

import lombok.Getter;

@Getter
public class FutuSnapshotResponse {

    @SerializedName("ret_code")
    private Integer retCode;
    @SerializedName("ret_msg")
    private String retMsg;
    private Data data;

    @Getter
    public static class Data {
        @SerializedName("snapshot_list")
        private List<Snapshot> snapshotList;

    }

    @Getter
    public static class Snapshot {
        private String code;
        @SerializedName("last_price")
        private BigDecimal lastPrice;
        @SerializedName("open_price")
        private BigDecimal openPrice;
        @SerializedName("prev_close_price")
        private BigDecimal prevClosePrice;
        @SerializedName("high_price")
        private BigDecimal highPrice;
        @SerializedName("low_price")
        private BigDecimal lowPrice;

    }
}
