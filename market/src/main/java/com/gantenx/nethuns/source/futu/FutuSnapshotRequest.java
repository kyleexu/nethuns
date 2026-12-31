package com.gantenx.nethuns.source.futu;

import java.util.ArrayList;
import java.util.List;

public class FutuSnapshotRequest {

    private List<String> code_list = new ArrayList<String>();

    public List<String> getCode_list() {
        return code_list;
    }

    public void setCode_list(List<String> code_list) {
        this.code_list = code_list == null ? new ArrayList<String>() : code_list;
    }
}
