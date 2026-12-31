package com.gantenx.nethuns.commons.utils;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;

public class CsvUtils {
    public static List<Long> getOpenDayList(long startTime, long endTime) {
        List<Long> timestampList = new ArrayList<>();
        try (InputStream is = CsvUtils.class.getClassLoader().getResourceAsStream("data/OPEN_DAY.csv")) {
            if (is == null) {
                throw new IllegalArgumentException("CSV resource not found: data/OPEN_DAY.csv");
            }
            try (BufferedReader br = new BufferedReader(new InputStreamReader(is))) {
                String line;
                while ((line = br.readLine()) != null) {
                    if (line.trim().isEmpty() || line.toLowerCase().startsWith("date")) {
                        continue;
                    }
                    long timestamp = DateUtils.getTimestamp(line.trim());
                    if (timestamp >= startTime && timestamp <= endTime) {
                        timestampList.add(timestamp);
                    }
                }
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        return timestampList;
    }
}
