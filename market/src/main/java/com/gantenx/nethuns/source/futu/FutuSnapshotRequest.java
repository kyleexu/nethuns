package com.gantenx.nethuns.source.futu;

import java.util.ArrayList;
import java.util.List;

import lombok.Getter;

@Getter
public class FutuSnapshotRequest {

    private List<String> code_list = new ArrayList<String>();

    public void setCode_list(List<String> code_list) {
        this.code_list = code_list == null ? new ArrayList<String>() : code_list;
    }
}
