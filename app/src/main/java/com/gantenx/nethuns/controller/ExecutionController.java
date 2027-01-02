package com.gantenx.nethuns.controller;

import com.gantenx.nethuns.controller.model.ExecutionStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import com.gantenx.nethuns.config.ExecutionConfig;
import com.gantenx.nethuns.commons.enums.ExecutionSource;

/**
 * 实盘下单仍未实现。该接口只报告当前执行源，避免前端误以为可以真下单。
 */
@RestController
@RequestMapping("/api/execution")
public class ExecutionController {

    @GetMapping
    public ExecutionStatus current() {
        ExecutionSource source = ExecutionConfig.resolve(ExecutionSource.PAPER);
        ExecutionStatus body = new ExecutionStatus();
        body.setSource(source.name().toLowerCase());
        body.setLiveOrdersImplemented(false);
        body.setPaperSupported(true);
        return body;
    }
}
