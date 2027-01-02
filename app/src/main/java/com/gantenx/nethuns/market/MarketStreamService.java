package com.gantenx.nethuns.market;

import javax.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import com.gantenx.nethuns.live.MarketStreamSupervisor;
import com.gantenx.nethuns.symbol.service.SymbolCatalog;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class MarketStreamService {

    private final boolean enabled;
    private final SymbolCatalog symbols;

    public MarketStreamService(@Value("${nethuns.market.stream:true}") boolean enabled, SymbolCatalog symbols) {
        this.enabled = enabled;
        this.symbols = symbols;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        if (!enabled) {
            log.info("Market WebSocket streams disabled");
            return;
        }
        symbols.loadFromDatabase();
        MarketStreamSupervisor.get().start();
        log.info("Market WebSocket streams started");
    }

    @Scheduled(fixedDelay = 2000)
    public void refreshSymbols() {
        try {
            boolean liveChanged = symbols.refresh();
            if (liveChanged && enabled) {
                MarketStreamSupervisor.get().reload();
                log.info("Market WebSocket streams reloaded after symbol catalog change");
            }
        } catch (RuntimeException error) {
            log.warn("Symbol catalog refresh failed", error);
        }
    }

    @PreDestroy
    public void stop() {
        MarketStreamSupervisor.get().stop();
    }
}
