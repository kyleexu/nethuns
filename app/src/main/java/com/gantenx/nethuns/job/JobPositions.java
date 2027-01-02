package com.gantenx.nethuns.job;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import com.gantenx.nethuns.commons.utils.DecimalUtils;
import com.gantenx.nethuns.model.job.JobOrder;
import com.gantenx.nethuns.model.job.JobPosition;

/**
 * 从订单还原仍未平掉的持仓。
 */
public final class JobPositions {

    private JobPositions() {}

    public static List<JobPosition> open(List<JobOrder> orders) {
        List<JobPosition> lots = new ArrayList<JobPosition>();
        if (orders == null) {
            return lots;
        }
        for (JobOrder order : orders) {
            if (order.getSide() == null) {
                continue;
            }
            if ("BUY".equals(order.getSide())) {
                JobPosition lot = new JobPosition();
                lot.setOrderId(order.getOrderId());
                lot.setPrice(order.getPrice());
                lot.setQuantity(order.getQuantity());
                lot.setBuyFee(order.getFee() == null ? DecimalUtils.ZERO : order.getFee());
                lot.setT(order.getTimestamp());
                lots.add(lot);
                continue;
            }
            if (!"SELL".equals(order.getSide())) {
                continue;
            }
            BigDecimal left = DecimalUtils.nz(order.getQuantity());
            while (DecimalUtils.isPositive(left) && !lots.isEmpty()) {
                JobPosition lot = lots.get(0);
                if (DecimalUtils.le(lot.getQuantity(), left)) {
                    left = DecimalUtils.subtract(left, lot.getQuantity());
                    lots.remove(0);
                } else {
                    BigDecimal before = lot.getQuantity();
                    BigDecimal remain = DecimalUtils.subtract(before, left);
                    if (lot.getBuyFee() != null && DecimalUtils.isPositive(before)) {
                        lot.setBuyFee(DecimalUtils.multiply(lot.getBuyFee(), DecimalUtils.divide(remain, before)));
                    }
                    lot.setQuantity(remain);
                    left = DecimalUtils.ZERO;
                }
            }
        }
        return lots;
    }
}
