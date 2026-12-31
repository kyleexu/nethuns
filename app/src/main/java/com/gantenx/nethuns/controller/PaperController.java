package com.gantenx.nethuns.controller;

import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.gantenx.nethuns.paper.PaperSessionService;

@RestController
@RequestMapping("/api/paper/session")
public class PaperController {

    private final PaperSessionService paper;

    public PaperController(PaperSessionService paper) {
        this.paper = paper;
    }

    @GetMapping
    public Map<String, Object> status() {
        return paper.status();
    }

    @PostMapping("/start")
    public Map<String, Object> start(@RequestBody(required = false) Map<String, Object> body) {
        String symbol = body == null || body.get("symbol") == null ? null : String.valueOf(body.get("symbol"));
        String strategyId = body == null || body.get("strategyId") == null ? null : String.valueOf(body.get("strategyId"));
        Long pollSeconds = null;
        if (body != null && body.get("pollSeconds") instanceof Number) {
            pollSeconds = ((Number) body.get("pollSeconds")).longValue();
        }
        return paper.start(symbol, strategyId, pollSeconds);
    }

    @PostMapping("/stop")
    public Map<String, Object> stop() {
        return paper.stop();
    }
}
