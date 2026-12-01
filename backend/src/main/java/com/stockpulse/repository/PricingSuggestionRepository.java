package com.stockpulse.repository;

import com.stockpulse.entity.PricingSuggestion;
import com.stockpulse.enums.SuggestionStatus;
import com.stockpulse.enums.TriggerReason;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface PricingSuggestionRepository extends JpaRepository<PricingSuggestion, Long> {

    @Query("SELECT ps FROM PricingSuggestion ps JOIN FETCH ps.product WHERE ps.status = :status ORDER BY ps.createdAt DESC")
    List<PricingSuggestion> findByStatusWithProduct(@Param("status") SuggestionStatus status);

    @Query("SELECT ps FROM PricingSuggestion ps JOIN FETCH ps.product ORDER BY ps.createdAt DESC")
    List<PricingSuggestion> findAllWithProductOrderByCreatedAtDesc();

    List<PricingSuggestion> findByProductIdOrderByCreatedAtDesc(String productId);

    boolean existsByProductIdAndTriggerReasonAndStatus(String productId, TriggerReason triggerReason, SuggestionStatus status);

    long countByStatus(SuggestionStatus status);

    boolean existsByProductIdAndStatus(String productId, SuggestionStatus status);
}
