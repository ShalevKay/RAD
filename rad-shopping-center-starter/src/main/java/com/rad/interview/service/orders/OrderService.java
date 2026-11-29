package com.rad.interview.service.orders;

import com.rad.interview.dto.orders.CreateOrderRequest;
import com.rad.interview.dto.orders.OrderItemRequest;
import com.rad.interview.exception.InsufficientStockException;
import com.rad.interview.exception.InvalidOrderException;
import com.rad.interview.exception.ProductNotFoundException;
import com.rad.interview.model.orders.PurchaseOrder;
import com.rad.interview.repository.orders.OrderRepository;
import com.rad.interview.repository.products.InventoryRepository;
import com.rad.interview.repository.products.ProductRepository;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {
    private static final int MAX_CUSTOMER_NAME_LENGTH = 160;
    private static final BigDecimal MAX_QUANTITY = BigDecimal.valueOf(Integer.MAX_VALUE);

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    private final InventoryRepository inventoryRepository;

    public OrderService(OrderRepository orderRepository,
                        ProductRepository productRepository,
                        InventoryRepository inventoryRepository) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.inventoryRepository = inventoryRepository;
    }

    // One transaction: if any step throws, every stock change and the order itself are rolled back.
    @Transactional
    public PurchaseOrder placeOrder(CreateOrderRequest request) {
        String customerName = validateCustomerName(request.customerName());
        Map<String, Integer> quantities = combineItems(request);   // 400 on invalid input

        for (String sku : quantities.keySet()) {
            if (!productRepository.existsById(sku)) {
                throw new ProductNotFoundException(sku);            // 404
            }
        }

        // Sorted by SKU so concurrent orders lock inventory rows in the same order (no deadlocks).
        for (Map.Entry<String, Integer> entry : new TreeMap<>(quantities).entrySet()) {
            if (inventoryRepository.decreaseStock(entry.getKey(), entry.getValue()) == 0) {
                throw new InsufficientStockException(entry.getKey()); // 409
            }
        }

        PurchaseOrder order = new PurchaseOrder(customerName);
        quantities.forEach(order::addItem);
        return orderRepository.save(order);
    }

    private static String validateCustomerName(String customerName) {
        String trimmed = customerName == null ? "" : customerName.trim();
        if (trimmed.isEmpty()) {
            throw new InvalidOrderException("Customer name is required.");
        }
        if (trimmed.length() > MAX_CUSTOMER_NAME_LENGTH) {
            throw new InvalidOrderException("Customer name must be at most 160 characters.");
        }
        return trimmed;
    }

    // Validates every item and sums repeated SKUs: [{A,2},{A,1}] -> {A=3}
    private static Map<String, Integer> combineItems(CreateOrderRequest request) {
        if (request.items() == null || request.items().isEmpty()) {
            throw new InvalidOrderException("Order must contain at least one item.");
        }
        Map<String, BigDecimal> totals = new LinkedHashMap<>();
        for (OrderItemRequest item : request.items()) {
            if (item == null || item.sku() == null || item.sku().isBlank()) {
                throw new InvalidOrderException("Each item must have a SKU.");
            }
            validateQuantity(item.quantity());
            totals.merge(item.sku().trim(), item.quantity(), BigDecimal::add);
        }

        Map<String, Integer> quantities = new LinkedHashMap<>();
        totals.forEach((sku, total) -> {
            if (total.compareTo(MAX_QUANTITY) > 0) {
                throw new InvalidOrderException("Total quantity for " + sku + " is too large.");
            }
            quantities.put(sku, total.intValueExact());
        });
        return quantities;
    }

    private static void validateQuantity(BigDecimal quantity) {
        if (quantity == null) {
            throw new InvalidOrderException("Each item must have a quantity.");
        }
        boolean wholeNumber = quantity.stripTrailingZeros().scale() <= 0;
        if (!wholeNumber || quantity.compareTo(BigDecimal.ONE) < 0 || quantity.compareTo(MAX_QUANTITY) > 0) {
            throw new InvalidOrderException("Quantity must be a whole number from 1 to 2147483647.");
        }
    }
}
