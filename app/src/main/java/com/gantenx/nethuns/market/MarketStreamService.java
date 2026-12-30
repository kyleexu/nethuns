package com.gantenx.nethuns.market;

import javax.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import com.gantenx.nethuns.live.MarketStreamSupervisor;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Service
public class MarketStreamService {

    private final boolean enabled;

    public MarketStreamService(@Value("${nethuns.market.stream:true}") boolean enabled) {
        this.enabled = enabled;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void start() {
        if (!enabled) {
            log.info("Market WebSocket streams disabled");
            return;
        }
        MarketStreamSupervisor.get().start();
        log.info("Market WebSocket streams started");
    }

    @PreDestroy
    public void stop() {
        MarketStreamSupervisor.get().stop();
    }
}
