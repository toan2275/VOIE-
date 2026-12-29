package com.example.voie.repository;

import com.example.voie.entity.DraftOrder;
import com.example.voie.entity.enums.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;

@Repository
public interface DraftOrderRepository extends JpaRepository<DraftOrder, String> {

    @Query("""
            SELECT o
            FROM DraftOrder o
            WHERE (:status IS NULL OR o.status = :status)
            ORDER BY o.createdAt DESC
            """)
    Page<DraftOrder> findByStatusFilter(@Param("status") OrderStatus status, Pageable pageable);

    @Query("""
            SELECT DISTINCT o
            FROM DraftOrder o
            LEFT JOIN FETCH o.items
            WHERE (:startAt IS NULL OR o.createdAt >= :startAt)
              AND (:endAt IS NULL OR o.createdAt <= :endAt)
            ORDER BY o.createdAt DESC
            """)
    List<DraftOrder> findAllWithItemsInRange(@Param("startAt") LocalDateTime startAt,
                                             @Param("endAt") LocalDateTime endAt);

    boolean existsByOrderCode(String orderCode);

    long countByOrderCodeStartingWith(String prefix);

    long countByStatus(OrderStatus status);

    java.util.Optional<DraftOrder> findTopByPhoneOrderByCreatedAtDesc(String phone);

    java.util.Optional<DraftOrder> findTopByPhoneAndStatusInOrderByCreatedAtDesc(String phone, List<OrderStatus> statuses);
}
