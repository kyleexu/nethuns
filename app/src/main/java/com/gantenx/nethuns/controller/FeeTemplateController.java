package com.gantenx.nethuns.controller;

import java.util.List;

import com.gantenx.nethuns.controller.model.IdResponse;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.gantenx.nethuns.model.fee.FeeTemplate;
import com.gantenx.nethuns.fee.FeeTemplateService;
import com.gantenx.nethuns.model.fee.FeeTemplateWriteRequest;

@RestController
@RequestMapping("/api/fee-templates")
public class FeeTemplateController {

    private final FeeTemplateService templates;

    public FeeTemplateController(FeeTemplateService templates) {
        this.templates = templates;
    }

    @GetMapping
    public List<FeeTemplate> list() {
        return templates.list();
    }

    @PostMapping
    public FeeTemplate create(@RequestBody(required = false) FeeTemplateWriteRequest request) {
        return templates.create(request);
    }

    @GetMapping("/{id}")
    public FeeTemplate detail(@PathVariable("id") String id) {
        return templates.get(id);
    }

    @PutMapping("/{id}")
    public FeeTemplate update(@PathVariable("id") String id,
            @RequestBody(required = false) FeeTemplateWriteRequest request) {
        return templates.update(id, request);
    }

    @DeleteMapping("/{id}")
    public IdResponse delete(@PathVariable("id") String id) {
        templates.delete(id);
        return IdResponse.of(id);
    }
}
