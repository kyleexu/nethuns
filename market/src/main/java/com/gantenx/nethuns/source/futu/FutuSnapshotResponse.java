package com.gantenx.nethuns.source.futu;

import java.math.BigDecimal;
import java.util.List;
import com.google.gson.annotations.SerializedName;

public class FutuSnapshotResponse {

    @SerializedName("ret_code")
    private Integer retCode;
    @SerializedName("ret_msg")
    private String retMsg;
    private Data data;

    public Integer getRetCode() {
        return retCode;
    }

    public String getRetMsg() {
        return retMsg;
    }

    public Data getData() {
        return data;
    }

    public static class Data {
        @SerializedName("snapshot_list")
        private List<Snapshot> snapshotList;

        public List<Snapshot> getSnapshotList() {
            return snapshotList;
        }
    }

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

        public String getCode() {
            return code;
        }

        public BigDecimal getLastPrice() {
            return lastPrice;
        }

        public BigDecimal getOpenPrice() {
            return openPrice;
        }

        public BigDecimal getPrevClosePrice() {
            return prevClosePrice;
        }

        public BigDecimal getHighPrice() {
            return highPrice;
        }

        public BigDecimal getLowPrice() {
            return lowPrice;
        }
    }
}
