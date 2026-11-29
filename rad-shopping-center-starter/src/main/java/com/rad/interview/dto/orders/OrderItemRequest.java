package com.rad.interview.dto.orders;

import java.math.BigDecimal;

// quantity is BigDecimal so that 1.5 or 2147483648 reach our validation (400)
// instead of being silently rounded or overflowing an int.
public record OrderItemRequest(String sku, BigDecimal quantity) {
}
