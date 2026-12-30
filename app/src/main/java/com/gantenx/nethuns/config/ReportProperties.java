package com.gantenx.nethuns.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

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
     * SQLite 文件路径。为空时使用 alpha/nethuns.db。
     */
    private String dbPath = "";

    public String getExportDir() {
        return exportDir;
    }

    public void setExportDir(String exportDir) {
        this.exportDir = exportDir;
    }

    public String getCorsOrigins() {
        return corsOrigins;
    }

    public void setCorsOrigins(String corsOrigins) {
        this.corsOrigins = corsOrigins;
    }

    public String getDbPath() {
        return dbPath;
    }

    public void setDbPath(String dbPath) {
        this.dbPath = dbPath;
    }
}
