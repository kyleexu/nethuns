package com.gantenx.nethuns.fee;

import com.gantenx.nethuns.model.FeeTemplate;
import com.gantenx.nethuns.model.FeeTemplateWriteRequest;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.PostConstruct;
import org.springframework.stereotype.Service;
import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.engine.config.FeeMode;
import com.gantenx.nethuns.engine.config.TradingConfig;
import com.gantenx.nethuns.persistence.FeeTemplateRepository;
import com.gantenx.nethuns.persistence.FeeTemplateRow;
import com.gantenx.nethuns.symbol.model.ListedSymbol;

@Service
public class FeeTemplateService {

    public static final BigDecimal DEFAULT_INITIAL_BALANCE = DecimalUtils.of("10000");

    private final FeeTemplateRepository templates;

    public FeeTemplateService(FeeTemplateRepository templates) {
        this.templates = templates;
    }

    @PostConstruct
    public void seedMissing() {
        seed("us-default", "美股默认", FeeMarkets.US, FeeMode.RATE.name(), DecimalUtils.of("0.001"));
        seed("hk-default", "港股默认", FeeMarkets.HK, FeeMode.RATE.name(), DecimalUtils.of("0.001"));
        seed("crypto-default", "加密货币默认", FeeMarkets.CRYPTO, FeeMode.RATE.name(), DecimalUtils.of("0.001"));
    }

    public List<FeeTemplate> list() {
        List<FeeTemplate> rows = new ArrayList<FeeTemplate>();
        for (FeeTemplateRow row : templates.list()) {
            rows.add(toTemplate(row));
        }
        return rows;
    }

    public FeeTemplate find(String id) {
        return toTemplate(templates.find(id));
    }

    public FeeTemplate get(String id) {
        FeeTemplate template = find(id);
        if (template == null) {
            throw new FeeTemplateNotFoundException("fee template not found");
        }
        return template;
    }

    public FeeTemplate create(FeeTemplateWriteRequest request) {
        FeeTemplate template = fromRequest(request);
        long now = System.currentTimeMillis();
        template.setId(UUID.randomUUID().toString().replace("-", "").substring(0, 16));
        template.setCreatedAt(now);
        template.setUpdatedAt(now);
        templates.insert(toRow(template));
        return template;
    }

    public FeeTemplate update(String id, FeeTemplateWriteRequest request) {
        FeeTemplate existing = get(id);
        FeeTemplate template = fromRequest(request);
        template.setId(existing.getId());
        template.setCreatedAt(existing.getCreatedAt());
        template.setUpdatedAt(System.currentTimeMillis());
        templates.update(toRow(template));
        return template;
    }

    public void delete(String id) {
        get(id);
        templates.delete(id);
    }

    public FeeTemplate resolve(ListedSymbol symbol, String templateId) {
        if (templateId != null && !templateId.trim().isEmpty()) {
            return get(templateId.trim());
        }
        FeeTemplate fallback = toTemplate(templates.findDefault(FeeMarkets.of(symbol)));
        if (fallback != null) {
            return fallback;
        }
        List<FeeTemplate> all = list();
        if (!all.isEmpty()) {
            return all.get(0);
        }
        throw new IllegalArgumentException("fee template is required");
    }

    public TradingConfig tradingConfig(BigDecimal initialBalance, FeeTemplate template) {
        return tradingConfig(initialBalance, template.getFeeMode(), template.getFeeValue());
    }

    public TradingConfig tradingConfig(BigDecimal initialBalance, String feeMode, BigDecimal feeValue) {
        BigDecimal balance = initialBalance == null ? DEFAULT_INITIAL_BALANCE : initialBalance;
        if (DecimalUtils.le(balance, DecimalUtils.ZERO)) {
            throw new IllegalArgumentException("initialBalance must be positive");
        }
        FeeMode mode = FeeMode.from(feeMode);
        BigDecimal value = feeValue == null ? DecimalUtils.of("0.001") : feeValue;
        return new TradingConfig(balance, mode, value, DecimalUtils.EPSILON);
    }

    private void seed(String id, String name, String market, String feeMode, BigDecimal feeValue) {
        if (find(id) != null) {
            return;
        }
        FeeTemplate template = new FeeTemplate();
        long now = System.currentTimeMillis();
        template.setId(id);
        template.setName(name);
        template.setMarket(market);
        template.setFeeMode(feeMode);
        template.setFeeValue(feeValue);
        template.setCreatedAt(now);
        template.setUpdatedAt(now);
        templates.insert(toRow(template));
    }

    private static FeeTemplateRow toRow(FeeTemplate template) {
        FeeTemplateRow row = new FeeTemplateRow();
        row.setId(template.getId());
        row.setName(template.getName());
        row.setMarket(template.getMarket());
        row.setFeeMode(template.getFeeMode());
        row.setFeeValue(template.getFeeValue());
        row.setCreatedAt(template.getCreatedAt());
        row.setUpdatedAt(template.getUpdatedAt());
        return row;
    }

    private static FeeTemplate toTemplate(FeeTemplateRow row) {
        if (row == null) {
            return null;
        }
        FeeTemplate template = new FeeTemplate();
        template.setId(row.getId());
        template.setName(row.getName());
        template.setMarket(row.getMarket());
        template.setFeeMode(row.getFeeMode());
        template.setFeeValue(row.getFeeValue());
        template.setCreatedAt(row.getCreatedAt() == null ? Long.valueOf(0L) : row.getCreatedAt());
        template.setUpdatedAt(row.getUpdatedAt() == null ? Long.valueOf(0L) : row.getUpdatedAt());
        return template;
    }

    private static FeeTemplate fromRequest(FeeTemplateWriteRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("fee template is required");
        }
        if (request.getName() == null || request.getName().trim().isEmpty()) {
            throw new IllegalArgumentException("name is required");
        }
        FeeMode mode = FeeMode.from(request.getFeeMode());
        if (request.getFeeValue() == null) {
            throw new IllegalArgumentException("feeValue is required");
        }
        BigDecimal value = request.getFeeValue();
        if (DecimalUtils.isNegative(value)) {
            throw new IllegalArgumentException("feeValue must be non-negative");
        }
        if (mode == FeeMode.RATE && DecimalUtils.gt(value, DecimalUtils.ONE)) {
            throw new IllegalArgumentException("fee rate must be between 0 and 1");
        }
        FeeTemplate template = new FeeTemplate();
        template.setName(request.getName().trim());
        template.setMarket(FeeMarkets.require(request.getMarket()));
        template.setFeeMode(mode.name());
        template.setFeeValue(value);
        return template;
    }
}
