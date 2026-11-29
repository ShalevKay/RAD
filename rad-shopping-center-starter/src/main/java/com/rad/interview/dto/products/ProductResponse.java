package com.rad.interview.dto.products;

import com.rad.interview.model.products.Inventory;
import com.rad.interview.model.products.Product;

public record ProductResponse(
        String sku,
        String model,
        String family,
        String name,
        String description,
        String imageUrl,
        String productUrl,
        int available) {

    public static ProductResponse from(Product product, Inventory inventory) {
        return new ProductResponse(
                product.getSku(),
                product.getModel(),
                product.getFamily(),
                product.getName(),
                product.getDescription(),
                product.getImageUrl(),
                product.getProductUrl(),
                inventory.getAvailable());
    }
}
