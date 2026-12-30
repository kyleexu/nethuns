package com.gantenx.nethuns.source.futu;

import java.util.List;
import com.google.gson.annotations.SerializedName;

public class FutuKlineResponse {

    @SerializedName("ret_code")
    private Integer retCode;
    @SerializedName("ret_msg")
    private String retMsg;
    private Data data;
    private Pagination pagination;

    public Integer getRetCode() {
        return retCode;
    }

    public String getRetMsg() {
        return retMsg;
    }

    public Data getData() {
        return data;
    }

    public Pagination getPagination() {
        return pagination;
    }

    public static class Data {
        @SerializedName("kline_list")
        private List<Bar> klineList;
        @SerializedName("next_time")
        private Long nextTime;
        @SerializedName("volume_precision")
        private Integer volumePrecision;

        public List<Bar> getKlineList() {
            return klineList;
        }

        public Long getNextTime() {
            return nextTime;
        }

        public Integer getVolumePrecision() {
            return volumePrecision;
        }
    }

    public static class Pagination {
        @SerializedName("has_more")
        private Boolean hasMore;
        @SerializedName("next_page_token")
        private String nextPageToken;

        public boolean hasMore() {
            return Boolean.TRUE.equals(hasMore);
        }

        public String getNextPageToken() {
            return nextPageToken;
        }
    }

    public static class Bar {
        private Integer date;
        @SerializedName("time_key")
        private Long timeKey;
        private Double open;
        private Double high;
        private Double low;
        private Double close;
        private Double volume;

        public Integer getDate() {
            return date;
        }

        public Long getTimeKey() {
            return timeKey;
        }

        public Double getOpen() {
            return open;
        }

        public Double getHigh() {
            return high;
        }

        public Double getLow() {
            return low;
        }

        public Double getClose() {
            return close;
        }

        public Double getVolume() {
            return volume;
        }
    }
}
