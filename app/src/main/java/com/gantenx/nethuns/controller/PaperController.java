package com.gantenx.nethuns.controller;

import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.gantenx.nethuns.paper.PaperSessionService;

@RestController
@RequestMapping("/api/paper/sessions")
public class PaperController {

    private final PaperSessionService paper;

    public PaperController(PaperSessionService paper) {
        this.paper = paper;
    }

    @GetMapping
    public List<Map<String, Object>> list() {
        return paper.list();
    }

    @PostMapping
    public Map<String, Object> start(@RequestBody(required = false) Map<String, Object> body) {
        String symbol = body == null || body.get("symbol") == null ? null : String.valueOf(body.get("symbol"));
        String strategyId = body == null || body.get("strategyId") == null ? null : String.valueOf(body.get("strategyId"));
        String period = body == null || body.get("period") == null ? null : String.valueOf(body.get("period"));
        Long pollSeconds = null;
        if (body != null && body.get("pollSeconds") instanceof Number) {
            pollSeconds = ((Number) body.get("pollSeconds")).longValue();
        }
        Double initialBalance = null;
        if (body != null && body.get("initialBalance") instanceof Number) {
            initialBalance = ((Number) body.get("initialBalance")).doubleValue();
        }
        String feeTemplateId = body == null || body.get("feeTemplateId") == null ? null
                : String.valueOf(body.get("feeTemplateId"));
        String feeMode = body == null || body.get("feeMode") == null ? null : String.valueOf(body.get("feeMode"));
        Double feeValue = null;
        if (body != null && body.get("feeValue") instanceof Number) {
            feeValue = ((Number) body.get("feeValue")).doubleValue();
        }
        Double addPct = null;
        if (body != null && body.get("addPct") instanceof Number) {
            addPct = ((Number) body.get("addPct")).doubleValue();
        }
        return paper.start(symbol, strategyId, pollSeconds, initialBalance, feeTemplateId, feeMode, feeValue, period, addPct);
    }

    @GetMapping("/{id}")
    public Map<String, Object> detail(@PathVariable("id") String id) {
        return paper.get(id);
    }

    @GetMapping("/{id}/chart")
    public Map<String, Object> chart(@PathVariable("id") String id) {
        return paper.chart(id);
    }

    @PostMapping("/{id}/stop")
    public Map<String, Object> stop(@PathVariable("id") String id) {
        return paper.stop(id);
    }

    @DeleteMapping("/{id}")
    public Map<String, Object> delete(@PathVariable("id") String id) {
        return paper.delete(id);
    }
}
