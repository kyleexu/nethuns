package com.gantenx.nethuns.source.futu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.google.gson.Gson;

class FutuSnapshotResponseTest {

    @Test
    void parsesLastPriceFromSnapshotPayload() {
        String json = "{"
                + "\"ret_code\":0,"
                + "\"ret_msg\":\"success\","
                + "\"data\":{\"snapshot_list\":[{\"code\":\"US.QQQ\",\"last_price\":512.34,\"open_price\":510.1,"
                + "\"high_price\":513.0,\"low_price\":509.2,\"prev_close_price\":508.8}]}"
                + "}";
        FutuSnapshotResponse response = new Gson().fromJson(json, FutuSnapshotResponse.class);
        assertEquals(0, response.getRetCode());
        assertEquals("US.QQQ", response.getData().getSnapshotList().get(0).getCode());
        assertEquals(0, DecimalUtils.of("512.34").compareTo(response.getData().getSnapshotList().get(0).getLastPrice()));
        assertEquals(0, DecimalUtils.of("513.0").compareTo(response.getData().getSnapshotList().get(0).getHighPrice()));
        assertEquals(0, DecimalUtils.of("508.8").compareTo(response.getData().getSnapshotList().get(0).getPrevClosePrice()));
    }
}
