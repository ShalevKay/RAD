package com.rad.interview.model.products;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "inventory")
public class Inventory {
    @Id
    @Column(length = 80)
    private String sku;
    @Column(nullable = false)
    private int available;
    @Version
    private long version;

    protected Inventory() {}

    public String getSku() { return sku; }
    public int getAvailable() { return available; }
    public long getVersion() { return version; }
}
