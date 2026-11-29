package com.rad.interview.repository.products;

import com.rad.interview.model.products.Inventory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface InventoryRepository extends JpaRepository<Inventory, String> {
}
