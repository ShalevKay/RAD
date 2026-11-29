package com.rad.interview.service.products;

import com.rad.interview.exception.ProductNotFoundException;
import com.rad.interview.model.products.Inventory;
import com.rad.interview.model.products.Product;
import com.rad.interview.repository.products.InventoryRepository;
import com.rad.interview.repository.products.ProductRepository;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;

@Service
public class ProductService {
    private final ProductRepository productRepository;
    private final InventoryRepository inventoryRepository;

    public ProductService(ProductRepository productRepository, InventoryRepository inventoryRepository) {
        this.productRepository = productRepository;
        this.inventoryRepository = inventoryRepository;
    }

    public List<Product> listProducts(String query, String family) {
        String normalizedQuery = normalize(query);
        String normalizedFamily = normalize(family);
        return productRepository.findAll().stream()
                .filter(product -> matchesQuery(product, normalizedQuery))
                .filter(product -> matchesFamily(product, normalizedFamily))
                .toList();
    }

    public Product getProduct(String sku) {
        return productRepository.findById(sku)
                .orElseThrow(() -> new ProductNotFoundException(sku));
    }

    // One query for all inventory rows, keyed by SKU, to avoid a query per product
    public Map<String, Inventory> getInventories() {
        return inventoryRepository.findAll().stream()
                .collect(Collectors.toMap(Inventory::getSku, Function.identity()));
    }

    public Inventory getInventory(String sku) {
        return inventoryRepository.findById(sku)
                .orElseThrow(() -> new ProductNotFoundException(sku));
    }

    // null or blank filter -> null, meaning "no filter"
    private static String normalize(String filter) {
        if (filter == null || filter.isBlank()) {
            return null;
        }
        return filter.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean matchesQuery(Product product, String query) {
        if (query == null) {
            return true;
        }
        return Stream.of(product.getSku(), product.getModel(), product.getName(), product.getDescription())
                .anyMatch(field -> field.toLowerCase(Locale.ROOT).contains(query));
    }

    private static boolean matchesFamily(Product product, String family) {
        return family == null || product.getFamily().toLowerCase(Locale.ROOT).equals(family);
    }
}
