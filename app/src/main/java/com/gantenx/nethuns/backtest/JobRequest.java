package com.gantenx.nethuns.backtest;

import com.google.gson.Gson;

/** Copies flattened job columns to and from a backtest request. */
public final class JobRequest {

    private static final Gson GSON = new Gson();

    private JobRequest() {}

    public static String specJson(BacktestRequest request) {
        return GSON.toJson(JobSpec.from(request));
    }

    public static JobSpec specOf(String specJson) {
        if (specJson == null || specJson.trim().isEmpty()) {
            return new JobSpec();
        }
        try {
            JobSpec spec = GSON.fromJson(specJson, JobSpec.class);
            return spec == null ? new JobSpec() : spec;
        } catch (RuntimeException ignored) {
            return new JobSpec();
        }
    }

    public static void fill(BacktestJob job, BacktestRequest request) {
        if (job == null || request == null) {
            return;
        }
        job.setSymbol(request.getSymbol());
        job.setStrategy(strategyLabel(request));
        job.setStrategyId(request.getStrategyId());
        job.setPeriod(request.getPeriod());
        job.setStartDate(request.getStartDate());
        job.setEndDate(request.getEndDate());
        job.setInitialBalance(request.getInitialBalance());
        job.setFeeTemplateId(request.getFeeTemplateId());
        job.setFeeTemplateName(request.getFeeTemplateName());
        job.setFeeMode(request.getFeeMode());
        job.setFeeValue(request.getFeeValue());
        job.setBuyPct(request.getBuyPct());
        job.setAddPct(request.getAddPct());
        job.setSellPct(request.getSellPct());
        job.setMaxPositionPct(request.getMaxPositionPct());
        job.setStopLossPct(request.getStopLossPct());
        job.setTakeProfitPct(request.getTakeProfitPct());
        job.setTrailStopPct(request.getTrailStopPct());
        job.setRsiPeriod(request.getRsiPeriod());
        job.setRsiBuy(request.getRsiBuy());
        job.setRsiSell(request.getRsiSell());
        job.setSpecJson(specJson(request));
    }

    public static BacktestRequest requestOf(BacktestJob job) {
        BacktestRequest request = new BacktestRequest();
        if (job == null) {
            return request;
        }
        request.setSymbol(job.getSymbol());
        request.setStrategy(job.getStrategy());
        request.setStrategyId(job.getStrategyId());
        request.setStrategyName(job.getStrategy());
        request.setPeriod(job.getPeriod());
        request.setStartDate(job.getStartDate());
        request.setEndDate(job.getEndDate());
        request.setInitialBalance(job.getInitialBalance());
        request.setFeeTemplateId(job.getFeeTemplateId());
        request.setFeeTemplateName(job.getFeeTemplateName());
        request.setFeeMode(job.getFeeMode());
        request.setFeeValue(job.getFeeValue());
        request.setBuyPct(job.getBuyPct());
        request.setAddPct(job.getAddPct());
        request.setSellPct(job.getSellPct());
        request.setMaxPositionPct(job.getMaxPositionPct());
        request.setStopLossPct(job.getStopLossPct());
        request.setTakeProfitPct(job.getTakeProfitPct());
        request.setTrailStopPct(job.getTrailStopPct());
        request.setRsiPeriod(job.getRsiPeriod());
        request.setRsiBuy(job.getRsiBuy());
        request.setRsiSell(job.getRsiSell());
        specOf(job.getSpecJson()).applyTo(request);
        return request;
    }

    public static ReportParams paramsOf(BacktestJob job) {
        ReportParams params = new ReportParams();
        if (job == null) {
            return params;
        }
        params.setRsiPeriod(job.getRsiPeriod());
        params.setRsiBuy(job.getRsiBuy());
        params.setRsiSell(job.getRsiSell());
        params.setStopLossPct(job.getStopLossPct());
        params.setTakeProfitPct(job.getTakeProfitPct());
        params.setTrailStopPct(job.getTrailStopPct());
        params.setBuyPct(job.getBuyPct());
        params.setAddPct(job.getAddPct());
        params.setSellPct(job.getSellPct());
        params.setMaxPositionPct(job.getMaxPositionPct());
        params.setStrategyId(job.getStrategyId());
        params.setStrategyName(job.getStrategy());
        params.setInitialBalance(job.getInitialBalance());
        params.setFeeTemplateId(job.getFeeTemplateId());
        params.setFeeTemplateName(job.getFeeTemplateName());
        params.setFeeMode(job.getFeeMode());
        params.setFeeValue(job.getFeeValue());
        JobSpec spec = specOf(job.getSpecJson());
        params.setIndicators(spec.getIndicators());
        params.setEntry(spec.getEntry());
        params.setExit(spec.getExit());
        return params;
    }

    private static String strategyLabel(BacktestRequest request) {
        if (request.getStrategyName() != null && !request.getStrategyName().trim().isEmpty()) {
            return request.getStrategyName().trim();
        }
        return request.hasRuleSpec() ? "RULES" : "RSI";
    }
}
