package com.rad.interview.controller.orders;

import com.rad.interview.dto.orders.CreateOrderRequest;
import com.rad.interview.dto.orders.OrderResponse;
import com.rad.interview.model.orders.PurchaseOrder;
import com.rad.interview.service.orders.OrderService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/orders")
public class OrderController {
    private final OrderService orderService;

    public OrderController(OrderService orderService) {
        this.orderService = orderService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public OrderResponse placeOrder(@RequestBody CreateOrderRequest request) {
        PurchaseOrder order = orderService.placeOrder(request);
        return OrderResponse.from(order);
    }
}
