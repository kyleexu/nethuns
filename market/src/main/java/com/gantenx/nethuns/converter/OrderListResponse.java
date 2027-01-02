package com.gantenx.nethuns.converter;

import java.util.List;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class OrderListResponse {

    private List<OrderList> orderLists;

    @Getter
    @Setter
    public static class OrderList {
        private long orderListId;
        private String contingencyType;
        private String listStatusType;
        private String listOrderStatus;
        private String listClientOrderId;
        private long transactionTime;
        private String symbol;
        private List<Order> orders;

        // Order class
        @Getter
        @Setter
        public static class Order {
            private String symbol;
            private long orderId;
            private String clientOrderId;

        }
    }
}
