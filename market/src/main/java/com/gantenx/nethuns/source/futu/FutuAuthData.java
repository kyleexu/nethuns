package com.gantenx.nethuns.source.futu;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class FutuAuthData {

    private String auth_type;
    private String credential_id;
    private String authorization;
    private long timestamp_ms;
    private String nonce;

}
