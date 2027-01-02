package com.gantenx.nethuns.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import com.gantenx.nethuns.engine.executor.TradeEventProxy;

@Configuration
public class TradeEventProxyConfig {

    @Bean
    public TradeEventProxy tradeEventProxy() {
        return new TradeEventProxy();
    }
}
