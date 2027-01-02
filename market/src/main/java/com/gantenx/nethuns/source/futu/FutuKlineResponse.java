package com.gantenx.nethuns.source.futu;

import java.math.BigDecimal;
import java.util.List;
import com.google.gson.annotations.SerializedName;

import lombok.Getter;

@Getter
public class FutuKlineResponse {

    @SerializedName("ret_code")
    private Integer retCode;
    @SerializedName("ret_msg")
    private String retMsg;
    private Data data;
    private Pagination pagination;

    @Getter
    public static class Data {
        @SerializedName("kline_list")
        private List<Bar> klineList;
        @SerializedName("next_time")
        private Long nextTime;
        @SerializedName("volume_precision")
        private Integer volumePrecision;

    }

    public static class Pagination {
        @SerializedName("has_more")
        private Boolean hasMore;
        @Getter
        @SerializedName("next_page_token")
        private String nextPageToken;

        public boolean hasMore() {
            return Boolean.TRUE.equals(hasMore);
        }

    }

    @Getter
    public static class Bar {
        private Integer date;
        @SerializedName("time_key")
        private Long timeKey;
        private BigDecimal open;
        private BigDecimal high;
        private BigDecimal low;
        private BigDecimal close;
        private BigDecimal volume;

    }
}
