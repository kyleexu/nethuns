package com.gantenx.nethuns.model.converter;

import com.gantenx.nethuns.model.fee.FeeTemplate;
import com.gantenx.nethuns.persistence.FeeTemplateRow;
import java.util.ArrayList;
import java.util.List;

public class FeeTemplateConverter {

    public static List<FeeTemplate> toTemplates(List<FeeTemplateRow> rows) {
        List<FeeTemplate> templates = new ArrayList<FeeTemplate>();
        for (FeeTemplateRow row : rows) {
            templates.add(toTemplate(row));
        }
        return templates;
    }

    public static FeeTemplateRow toRow(FeeTemplate template) {
        FeeTemplateRow row = new FeeTemplateRow();
        row.setId(template.getId());
        row.setName(template.getName());
        row.setMarket(template.getMarket());
        row.setFeeMode(template.getFeeMode());
        row.setFeeValue(template.getFeeValue());
        row.setCreatedAt(template.getCreatedAt());
        row.setUpdatedAt(template.getUpdatedAt());
        return row;
    }

    public static FeeTemplate toTemplate(FeeTemplateRow row) {
        if (row == null) {
            return null;
        }
        FeeTemplate template = new FeeTemplate();
        template.setId(row.getId());
        template.setName(row.getName());
        template.setMarket(row.getMarket());
        template.setFeeMode(row.getFeeMode());
        template.setFeeValue(row.getFeeValue());
        template.setCreatedAt(row.getCreatedAt() == null ? Long.valueOf(0L) : row.getCreatedAt());
        template.setUpdatedAt(row.getUpdatedAt() == null ? Long.valueOf(0L) : row.getUpdatedAt());
        return template;
    }
}
