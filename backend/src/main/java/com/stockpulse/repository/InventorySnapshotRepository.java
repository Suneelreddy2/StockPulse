package com.stockpulse.repository;

import com.stockpulse.entity.InventorySnapshot;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface InventorySnapshotRepository extends JpaRepository<InventorySnapshot, Long> {

    List<InventorySnapshot> findTop30ByOrderByTimestampDesc();

    List<InventorySnapshot> findByProductIdOrderByTimestampDesc(String productId);
}
