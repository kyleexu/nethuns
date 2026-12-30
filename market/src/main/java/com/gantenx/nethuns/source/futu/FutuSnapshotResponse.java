package com.gantenx.nethuns.source.futu;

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
        private Double lastPrice;
        @SerializedName("open_price")
        private Double openPrice;
        @SerializedName("prev_close_price")
        private Double prevClosePrice;
        @SerializedName("high_price")
        private Double highPrice;
        @SerializedName("low_price")
        private Double lowPrice;

        public String getCode() {
            return code;
        }

        public Double getLastPrice() {
            return lastPrice;
        }

        public Double getOpenPrice() {
            return openPrice;
        }

        public Double getPrevClosePrice() {
            return prevClosePrice;
        }

        public Double getHighPrice() {
            return highPrice;
        }

        public Double getLowPrice() {
            return lowPrice;
        }
    }
}
