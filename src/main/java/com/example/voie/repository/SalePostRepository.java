package com.example.voie.repository;

import com.example.voie.entity.SalePost;
import com.example.voie.entity.enums.CommentReplyStatus;
import com.example.voie.entity.enums.PostPlatform;
import com.example.voie.entity.enums.PostStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface SalePostRepository extends JpaRepository<SalePost, String> {

    @Query("""
            SELECT sp
            FROM SalePost sp
            LEFT JOIN FETCH sp.product p
            LEFT JOIN FETCH p.category
            WHERE (:startAt IS NULL OR sp.createdAt >= :startAt)
              AND (:endAt IS NULL OR sp.createdAt <= :endAt)
            ORDER BY sp.createdAt DESC
            """)
    List<SalePost> findWithProductInRange(@Param("startAt") LocalDateTime startAt,
                                          @Param("endAt") LocalDateTime endAt);

    boolean existsByPostCode(String postCode);

    boolean existsByExternalPostId(String externalPostId);

    @Query("""
            SELECT sp
            FROM SalePost sp
            LEFT JOIN FETCH sp.product p
            LEFT JOIN FETCH p.category
            WHERE sp.id = :id
            """)
    Optional<SalePost> findByIdWithProduct(@Param("id") String id);

    @Query("""
            SELECT sp
            FROM SalePost sp
            LEFT JOIN FETCH sp.product p
            LEFT JOIN FETCH p.category
            WHERE sp.externalPostId = :externalPostId
            """)
    Optional<SalePost> findByExternalPostIdWithProduct(@Param("externalPostId") String externalPostId);

    default Page<SalePost> findFiltered(PostStatus status, PostPlatform platform, Pageable pageable) {
        return findFilteredWithQueue(
                status,
                platform,
                null,
                List.of(CommentReplyStatus.PENDING, CommentReplyStatus.DRAFT_GENERATED, CommentReplyStatus.FAILED),
                pageable
        );
    }

    @Query(value = """
            SELECT sp
            FROM SalePost sp
            LEFT JOIN FETCH sp.product p
            LEFT JOIN FETCH p.category
            WHERE (:status IS NULL OR sp.status = :status)
              AND (:platform IS NULL OR sp.platform = :platform)
              AND (
                :queue IS NULL OR :queue = '' OR :queue = 'ALL'
                OR (:queue = 'PENDING' AND EXISTS (
                    SELECT 1 FROM PostComment c WHERE c.salePost = sp AND c.replyStatus IN :pendingStatuses
                ))
                OR (:queue = 'HAS_ORDERS' AND EXISTS (
                    SELECT 1 FROM PostComment c WHERE c.salePost = sp AND c.draftOrder IS NOT NULL
                ))
                OR (:queue = 'PROCESSED' AND NOT EXISTS (
                    SELECT 1 FROM PostComment c WHERE c.salePost = sp AND c.replyStatus IN :pendingStatuses
                ))
              )
            ORDER BY sp.createdAt DESC
            """,
            countQuery = """
            SELECT COUNT(sp)
            FROM SalePost sp
            WHERE (:status IS NULL OR sp.status = :status)
              AND (:platform IS NULL OR sp.platform = :platform)
              AND (
                :queue IS NULL OR :queue = '' OR :queue = 'ALL'
                OR (:queue = 'PENDING' AND EXISTS (
                    SELECT 1 FROM PostComment c WHERE c.salePost = sp AND c.replyStatus IN :pendingStatuses
                ))
                OR (:queue = 'HAS_ORDERS' AND EXISTS (
                    SELECT 1 FROM PostComment c WHERE c.salePost = sp AND c.draftOrder IS NOT NULL
                ))
                OR (:queue = 'PROCESSED' AND NOT EXISTS (
                    SELECT 1 FROM PostComment c WHERE c.salePost = sp AND c.replyStatus IN :pendingStatuses
                ))
              )
            """)
    Page<SalePost> findFilteredWithQueue(
            @Param("status") PostStatus status,
            @Param("platform") PostPlatform platform,
            @Param("queue") String queue,
            @Param("pendingStatuses") List<CommentReplyStatus> pendingStatuses,
            Pageable pageable);
}
