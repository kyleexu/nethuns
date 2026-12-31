package com.gantenx.nethuns.engine.model;

import java.math.BigDecimal;

public class ReportOrder {

    private long t;
    private String date;
    private String side;
    private BigDecimal price;
    private BigDecimal quantity;
    private BigDecimal fee;

    public long getT() {
        return t;
    }

    public void setT(long t) {
        this.t = t;
    }

    public String getDate() {
        return date;
    }

    public void setDate(String date) {
        this.date = date;
    }

    public String getSide() {
        return side;
    }

    public void setSide(String side) {
        this.side = side;
    }

    public BigDecimal getPrice() {
        return price;
    }

    public void setPrice(BigDecimal price) {
        this.price = price;
    }

    public BigDecimal getQuantity() {
        return quantity;
    }

    public void setQuantity(BigDecimal quantity) {
        this.quantity = quantity;
    }

    public BigDecimal getFee() {
        return fee;
    }

    public void setFee(BigDecimal fee) {
        this.fee = fee;
    }
}
