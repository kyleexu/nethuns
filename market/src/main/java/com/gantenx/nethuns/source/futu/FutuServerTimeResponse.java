package com.gantenx.nethuns.source.futu;

import com.google.gson.annotations.SerializedName;

public class FutuServerTimeResponse {
    @SerializedName("server_time_ms")
    private String serverTimeMs;

    public Long getServerTimeMs() {
        if (serverTimeMs == null || serverTimeMs.trim().isEmpty()) {
            return null;
        }
        try {
            return Long.valueOf(serverTimeMs.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
