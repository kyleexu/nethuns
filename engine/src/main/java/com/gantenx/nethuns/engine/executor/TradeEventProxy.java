package com.gantenx.nethuns.engine.executor;

import java.util.concurrent.ConcurrentHashMap;
import com.gantenx.nethuns.engine.broker.Broker;
import com.gantenx.nethuns.engine.broker.LedgerBroker;
import com.gantenx.nethuns.commons.enums.BrokerKind;

/**
 * 接收全部执行事件。处理 New；任务已创建则拦截；正常情况下分发给该任务的执行器。
 */
public class TradeEventProxy implements TradeEventConsumer {

    private final ConcurrentHashMap<String, TradeRuntime> tasks = new ConcurrentHashMap<String, TradeRuntime>();

    @Override
    public synchronized void onEvent(TradeEvent event) {
        if (event == null || event.getType() == null) {
            throw new IllegalArgumentException("Trade event is required");
        }
        if (event.getType() == TradeEvent.Type.CREATE) {
            create(event.getCreated());
            return;
        }
        String jobId = requireJobId(event.getJobId());
        TradeRuntime runtime = tasks.get(jobId);
        if (runtime == null) {
            throw new IllegalStateException("Task has not been created: " + jobId);
        }
        runtime.onEvent(event);
    }

    public synchronized TradeRuntime runtime(String jobId) {
        TradeRuntime runtime = tasks.get(requireJobId(jobId));
        if (runtime == null) {
            throw new IllegalStateException("Task has not been created: " + jobId);
        }
        return runtime;
    }

    public synchronized void release(String jobId) {
        tasks.remove(requireJobId(jobId));
    }

    public synchronized boolean created(String jobId) {
        return tasks.containsKey(requireJobId(jobId));
    }

    private void create(TradeNew created) {
        if (created == null) {
            throw new IllegalArgumentException("New event is required");
        }
        String jobId = created.getJobId();
        if (tasks.containsKey(jobId)) {
            throw new IllegalStateException("Task already created: " + jobId);
        }
        Broker broker = createBroker(created);
        tasks.put(jobId, new TradeRuntime(created.getSymbol(), created.getStrategy(), created.getConfig(), broker));
    }

    private static Broker createBroker(TradeNew created) {
        if (created.getBrokerKind() == BrokerKind.MOCK) {
            return new LedgerBroker(created.getTrading());
        }
        throw new IllegalArgumentException("Live broker is not implemented: " + created.getBrokerKind());
    }

    private static String requireJobId(String jobId) {
        if (jobId == null || jobId.trim().isEmpty()) {
            throw new IllegalArgumentException("Job id is required");
        }
        return jobId.trim();
    }
}
