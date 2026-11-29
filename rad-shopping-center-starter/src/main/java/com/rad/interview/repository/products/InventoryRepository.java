package com.rad.interview.repository.products;

import com.rad.interview.model.products.Inventory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface InventoryRepository extends JpaRepository<Inventory, String> {

    // Check and deduct in one statement: returns 1 if stock was deducted, 0 if not enough stock.
    @Modifying
    @Query("""
            update Inventory i
            set i.available = i.available - :quantity, i.version = i.version + 1
            where i.sku = :sku and i.available >= :quantity
            """)
    int decreaseStock(@Param("sku") String sku, @Param("quantity") int quantity);
}
