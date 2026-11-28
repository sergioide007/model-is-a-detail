package com.codigosintetico.llmport.usage.infrastructure;

import java.math.BigDecimal;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface SpringDataUsageRepository extends JpaRepository<LlmCallEntity, String> {

    @Query("SELECT COALESCE(SUM(c.costUsd), 0) FROM LlmCallEntity c WHERE c.calledAt >= :from")
    BigDecimal spentSince(@Param("from") Instant from);

    @Query("SELECT COUNT(c) FROM LlmCallEntity c WHERE c.calledAt >= :from")
    int callsSince(@Param("from") Instant from);
}
