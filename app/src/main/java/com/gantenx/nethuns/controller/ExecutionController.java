package com.gantenx.nethuns.controller;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.gantenx.nethuns.config.ExecutionConfig;
import com.gantenx.nethuns.execution.ExecutionSource;

/**
 * 实盘下单仍未实现。该接口只报告当前执行源，避免前端误以为可以真下单。
 */
@RestController
@RequestMapping("/api/execution")
public class ExecutionController {

    @GetMapping
    public Map<String, Object> current() {
        ExecutionSource source = ExecutionConfig.resolve(ExecutionSource.PAPER);
        Map<String, Object> body = new LinkedHashMap<String, Object>();
        body.put("source", source.name().toLowerCase());
        body.put("liveOrdersImplemented", false);
        body.put("paperSupported", true);
        return body;
    }
}
