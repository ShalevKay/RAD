package com.rad.interview.service.products;

import com.rad.interview.exception.ProductNotFoundException;
import com.rad.interview.model.products.Inventory;
import com.rad.interview.model.products.Product;
import com.rad.interview.repository.products.InventoryRepository;
import com.rad.interview.repository.products.ProductRepository;
import org.springframework.stereotype.Service;

@Service
public class ProductService {
    private final ProductRepository productRepository;
    private final InventoryRepository inventoryRepository;

    public ProductService(ProductRepository productRepository, InventoryRepository inventoryRepository) {
        this.productRepository = productRepository;
        this.inventoryRepository = inventoryRepository;
    }

    public Product getProduct(String sku) {
        return productRepository.findById(sku)
                .orElseThrow(() -> new ProductNotFoundException(sku));
    }

    public Inventory getInventory(String sku) {
        return inventoryRepository.findById(sku)
                .orElseThrow(() -> new ProductNotFoundException(sku));
    }
}
