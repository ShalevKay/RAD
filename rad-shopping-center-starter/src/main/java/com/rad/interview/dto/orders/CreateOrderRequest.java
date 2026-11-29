package com.rad.interview.dto.orders;

import java.util.List;

public record CreateOrderRequest(String customerName, List<OrderItemRequest> items) {
}
