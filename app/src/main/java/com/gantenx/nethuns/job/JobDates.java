package com.gantenx.nethuns.job;

import com.gantenx.nethuns.commons.utils.DateUtils;

/**
 * 任务日期解析。
 */
public final class JobDates {

    private JobDates() {}

    public static long parseDate(String raw) {
        if (raw == null) {
            throw new IllegalArgumentException("date is required");
        }
        String value = raw.trim().replace("-", "");
        if (value.length() != 8) {
            throw new IllegalArgumentException("date must be yyyyMMdd or yyyy-MM-dd");
        }
        return DateUtils.getTimestamp(value);
    }
}
