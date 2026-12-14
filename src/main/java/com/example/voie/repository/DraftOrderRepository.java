package com.example.voie.repository;

import com.example.voie.entity.DraftOrder;
import com.example.voie.entity.enums.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface DraftOrderRepository extends JpaRepository<DraftOrder, String> {

    @Query("""
            SELECT o
            FROM DraftOrder o
            WHERE (:status IS NULL OR o.status = :status)
            ORDER BY o.createdAt DESC
            """)
    Page<DraftOrder> findByStatusFilter(@Param("status") OrderStatus status, Pageable pageable);

    boolean existsByOrderCode(String orderCode);

    long countByOrderCodeStartingWith(String prefix);
}
