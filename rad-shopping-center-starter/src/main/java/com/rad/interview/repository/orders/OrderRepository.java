package com.rad.interview.repository.orders;

import com.rad.interview.model.orders.PurchaseOrder;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<PurchaseOrder, Long> {
}
