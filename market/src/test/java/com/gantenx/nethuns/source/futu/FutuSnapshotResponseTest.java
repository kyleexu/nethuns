package com.gantenx.nethuns.source.futu;

import static org.junit.jupiter.api.Assertions.assertEquals;
import org.junit.jupiter.api.Test;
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
        assertEquals(512.34, response.getData().getSnapshotList().get(0).getLastPrice(), 1e-9);
        assertEquals(513.0, response.getData().getSnapshotList().get(0).getHighPrice(), 1e-9);
        assertEquals(508.8, response.getData().getSnapshotList().get(0).getPrevClosePrice(), 1e-9);
    }
}
