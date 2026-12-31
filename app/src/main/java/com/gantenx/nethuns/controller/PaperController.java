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
        Long pollSeconds = null;
        if (body != null && body.get("pollSeconds") instanceof Number) {
            pollSeconds = ((Number) body.get("pollSeconds")).longValue();
        }
        return paper.start(symbol, strategyId, pollSeconds);
    }

    @GetMapping("/{id}")
    public Map<String, Object> detail(@PathVariable("id") String id) {
        return paper.get(id);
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
