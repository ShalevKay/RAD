package com.rad.interview.model.products;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "products")
public class Product {
    @Id
    @Column(length = 80)
    private String sku;
    @Column(nullable = false, length = 120)
    private String model;
    @Column(nullable = false, length = 120)
    private String family;
    @Column(nullable = false, length = 180)
    private String name;
    @Column(nullable = false, length = 1000)
    private String description;
    @Column(nullable = false, length = 1000)
    private String imageUrl;
    @Column(nullable = false, length = 1000)
    private String productUrl;

    protected Product() {}

    public String getSku() { return sku; }
    public String getModel() { return model; }
    public String getFamily() { return family; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getImageUrl() { return imageUrl; }
    public String getProductUrl() { return productUrl; }
}
