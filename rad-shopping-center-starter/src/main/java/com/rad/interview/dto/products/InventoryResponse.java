package com.rad.interview.dto.products;

import com.rad.interview.model.products.Inventory;

public record InventoryResponse(String sku, int available) {

    public static InventoryResponse from(Inventory inventory) {
        return new InventoryResponse(inventory.getSku(), inventory.getAvailable());
    }
}
