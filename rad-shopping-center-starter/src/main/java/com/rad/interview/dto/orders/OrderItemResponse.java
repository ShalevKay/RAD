package com.rad.interview.dto.orders;

import com.rad.interview.model.orders.OrderItem;

public record OrderItemResponse(String sku, int quantity) {

    public static OrderItemResponse from(OrderItem item) {
        return new OrderItemResponse(item.getSku(), item.getQuantity());
    }
}
