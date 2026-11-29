package com.rad.interview.model.orders;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.Table;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "orders")
public class PurchaseOrder {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "customer_name", nullable = false, length = 160)
    private String customerName;

    @Column(name = "idempotency_key", length = 100)
    private String idempotencyKey;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL)
    private List<OrderItem> items = new ArrayList<>();

    protected PurchaseOrder() {}

    public PurchaseOrder(String customerName) {
        this.customerName = customerName;
    }

    public PurchaseOrder(String customerName, String idempotencyKey) {
        this.customerName = customerName;
        this.idempotencyKey = idempotencyKey;
    }

    public void addItem(String sku, int quantity) {
        items.add(new OrderItem(this, sku, quantity));
    }

    public Long getId() { return id; }
    public String getCustomerName() { return customerName; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public List<OrderItem> getItems() { return List.copyOf(items); }
}
