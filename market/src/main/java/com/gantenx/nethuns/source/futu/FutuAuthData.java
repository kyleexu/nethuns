package com.gantenx.nethuns.source.futu;

import lombok.Data;

@Data
public class FutuAuthData {

    private String auth_type;
    private String credential_id;
    private String authorization;
    private long timestamp_ms;
    private String nonce;

}
