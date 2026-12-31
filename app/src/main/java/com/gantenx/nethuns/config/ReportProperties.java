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

    /**
     * PostgreSQL 连接配置。url 非空时使用 PostgreSQL，否则使用 dbPath 指向的 SQLite。
     */
    private final Postgres postgres = new Postgres();

    public Postgres getPostgres() {
        return postgres;
    }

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

    public static class Postgres {
        private String url = "";
        private String username = "";
        private String password = "";

        public String getUrl() {
            return url;
        }

        public void setUrl(String url) {
            this.url = url;
        }

        public String getUsername() {
            return username;
        }

        public void setUsername(String username) {
            this.username = username;
        }

        public String getPassword() {
            return password;
        }

        public void setPassword(String password) {
            this.password = password;
        }
    }
}
