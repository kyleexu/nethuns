package com.gantenx.nethuns.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import lombok.Data;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
@ConfigurationProperties(prefix = "nethuns")
public class ReportProperties {

    /**
     * 逗号分隔的导出目录。为空时自动扫描 cwd 下常见的 alpha/export 位置。
     */
    private String exportDir = "";

    /**
     * 允许访问 API 的前端源，逗号分隔。
     */
    private String corsOrigins = "http://localhost:5173";

    /**
     * PostgreSQL 连接配置。
     */
    private final Postgres postgres = new Postgres();

    @Data
    public static class Postgres {
        private String url = "";
        private String username = "";
        private String password = "";

            }
}
