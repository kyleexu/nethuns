package com.gantenx.nethuns.engine.model;

public class ReportOrder {

    private long t;
    private String date;
    private String side;
    private double price;
    private double quantity;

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

    public double getPrice() {
        return price;
    }

    public void setPrice(double price) {
        this.price = price;
    }

    public double getQuantity() {
        return quantity;
    }

    public void setQuantity(double quantity) {
        this.quantity = quantity;
    }
}
