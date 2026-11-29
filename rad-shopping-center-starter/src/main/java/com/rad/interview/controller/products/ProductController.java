package com.rad.interview.controller.products;

import com.rad.interview.dto.products.InventoryResponse;
import com.rad.interview.dto.products.ProductResponse;
import com.rad.interview.model.products.Inventory;
import com.rad.interview.model.products.Product;
import com.rad.interview.service.products.ProductService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
public class ProductController {
    private final ProductService productService;

    public ProductController(ProductService productService) {
        this.productService = productService;
    }

    @GetMapping("/{sku}")
    public ProductResponse getProduct(@PathVariable String sku) {
        Product product = productService.getProduct(sku);
        Inventory inventory = productService.getInventory(sku);
        return ProductResponse.from(product, inventory);
    }

    @GetMapping("/{sku}/inventory")
    public InventoryResponse getInventory(@PathVariable String sku) {
        return InventoryResponse.from(productService.getInventory(sku));
    }
}
