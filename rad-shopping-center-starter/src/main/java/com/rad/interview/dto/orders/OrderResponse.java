package com.rad.interview.dto.orders;

import com.rad.interview.model.orders.PurchaseOrder;
import java.util.List;

public record OrderResponse(Long id, String customerName, List<OrderItemResponse> items) {

    public static OrderResponse from(PurchaseOrder order) {
        return new OrderResponse(
                order.getId(),
                order.getCustomerName(),
                order.getItems().stream().map(OrderItemResponse::from).toList());
    }
}
