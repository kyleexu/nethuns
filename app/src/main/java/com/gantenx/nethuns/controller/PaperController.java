package com.gantenx.nethuns.controller;

import java.util.List;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.gantenx.nethuns.paper.PaperChart;
import com.gantenx.nethuns.paper.PaperSession;
import com.gantenx.nethuns.paper.PaperSessionService;
import com.gantenx.nethuns.paper.PaperStartRequest;

@RestController
@RequestMapping("/api/paper/sessions")
public class PaperController {

    private final PaperSessionService paper;

    public PaperController(PaperSessionService paper) {
        this.paper = paper;
    }

    @GetMapping
    public List<PaperSession> list() {
        return paper.list();
    }

    @PostMapping
    public PaperSession start(@RequestBody(required = false) PaperStartRequest body) {
        PaperStartRequest request = body == null ? new PaperStartRequest() : body;
        return paper.start(request.getSymbol(), request.getStrategyId(), request.getPollSeconds(),
                request.getInitialBalance(), request.getFeeTemplateId(), request.getFeeMode(), request.getFeeValue(),
                request.getPeriod());
    }

    @GetMapping("/{id}")
    public PaperSession detail(@PathVariable("id") String id) {
        return paper.get(id);
    }

    @GetMapping("/{id}/chart")
    public PaperChart chart(@PathVariable("id") String id) {
        return paper.chart(id);
    }

    @PostMapping("/{id}/stop")
    public PaperSession stop(@PathVariable("id") String id) {
        return paper.stop(id);
    }

    @DeleteMapping("/{id}")
    public IdResponse delete(@PathVariable("id") String id) {
        return paper.delete(id);
    }
}
