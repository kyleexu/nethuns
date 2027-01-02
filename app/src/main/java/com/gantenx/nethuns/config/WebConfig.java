package com.gantenx.nethuns.config;

import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
@EnableConfigurationProperties(ReportProperties.class)
public class WebConfig implements WebMvcConfigurer {

    private final ReportProperties properties;

    public WebConfig(ReportProperties properties) {
        this.properties = properties;
    }

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**").allowedOrigins(splitOrigins(properties.getCorsOrigins()))
                .allowedMethods("GET", "POST", "PUT", "DELETE", "OPTIONS").allowedHeaders("*");
    }

    public static String[] splitOrigins(String raw) {
        List<String> origins = new ArrayList<String>();
        if (raw != null) {
            String[] parts = raw.split(",");
            for (int i = 0; i < parts.length; i++) {
                String origin = parts[i].trim();
                if (!origin.isEmpty()) {
                    origins.add(origin);
                }
            }
        }
        if (origins.isEmpty()) {
            origins.add("http://localhost:5173");
        }
        return origins.toArray(new String[origins.size()]);
    }
}
