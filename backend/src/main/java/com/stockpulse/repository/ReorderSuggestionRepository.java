package com.stockpulse.repository;

import com.stockpulse.entity.ReorderSuggestion;
import com.stockpulse.enums.SuggestionStatus;
import com.stockpulse.enums.TriggerReason;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ReorderSuggestionRepository extends JpaRepository<ReorderSuggestion, Long> {

    @Query("SELECT rs FROM ReorderSuggestion rs JOIN FETCH rs.product WHERE rs.status = :status ORDER BY rs.createdAt DESC")
    List<ReorderSuggestion> findByStatusWithProduct(@Param("status") SuggestionStatus status);

    @Query("SELECT rs FROM ReorderSuggestion rs JOIN FETCH rs.product ORDER BY rs.createdAt DESC")
    List<ReorderSuggestion> findAllWithProductOrderByCreatedAtDesc();

    List<ReorderSuggestion> findByProductIdOrderByCreatedAtDesc(String productId);

    boolean existsByProductIdAndTriggerReasonAndStatus(String productId, TriggerReason triggerReason, SuggestionStatus status);

    long countByStatus(SuggestionStatus status);
}
