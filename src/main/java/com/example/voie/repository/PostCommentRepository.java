package com.example.voie.repository;

import com.example.voie.entity.PostComment;
import com.example.voie.entity.enums.CommentIntent;
import com.example.voie.entity.enums.CommentReplyStatus;
import com.example.voie.entity.enums.OrderStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PostCommentRepository extends JpaRepository<PostComment, String> {

        Optional<PostComment> findByExternalCommentId(String externalCommentId);

        @Query("""
                        SELECT c
                        FROM PostComment c
                        LEFT JOIN FETCH c.salePost sp
                        LEFT JOIN FETCH sp.product p
                        LEFT JOIN FETCH c.draftOrder o
                        WHERE (:startAt IS NULL OR c.createdAt >= :startAt)
                          AND (:endAt IS NULL OR c.createdAt <= :endAt)
                        ORDER BY c.createdAt DESC
                        """)
        List<PostComment> findWithDetailsInRange(
                        @Param("startAt") LocalDateTime startAt,
                        @Param("endAt") LocalDateTime endAt);

        boolean existsByExternalCommentId(String externalCommentId);

        @Query("""
                        SELECT c
                        FROM PostComment c
                        JOIN FETCH c.draftOrder o
                        WHERE c.salePost.id = :salePostId
                          AND c.authorExternalId = :authorExternalId
                          AND o.status = :orderStatus
                          AND o.needsManualReview = TRUE
                        ORDER BY c.createdAt DESC
                        """)
        List<PostComment> findUnresolvedOrderCommentsByExternalAuthor(
                        @Param("salePostId") String salePostId,
                        @Param("authorExternalId") String authorExternalId,
                        @Param("orderStatus") OrderStatus orderStatus);

        @Query("""
                        SELECT c
                        FROM PostComment c
                        JOIN FETCH c.draftOrder o
                        WHERE c.salePost.id = :salePostId
                          AND LOWER(c.authorName) = LOWER(:authorName)
                          AND o.status = :orderStatus
                          AND o.needsManualReview = TRUE
                        ORDER BY c.createdAt DESC
                        """)
        List<PostComment> findUnresolvedOrderCommentsByAuthorName(
                        @Param("salePostId") String salePostId,
                        @Param("authorName") String authorName,
                        @Param("orderStatus") OrderStatus orderStatus);

        @Query("""
                        SELECT c
                        FROM PostComment c
                        JOIN FETCH c.draftOrder o
                        WHERE c.salePost.id = :salePostId
                          AND c.authorExternalId = :authorExternalId
                        ORDER BY c.createdAt DESC
                        """)
        List<PostComment> findRecentOrderCommentsByExternalAuthor(
                        @Param("salePostId") String salePostId,
                        @Param("authorExternalId") String authorExternalId);

        @Query("""
                        SELECT c
                        FROM PostComment c
                        JOIN FETCH c.draftOrder o
                        WHERE c.salePost.id = :salePostId
                          AND LOWER(c.authorName) = LOWER(:authorName)
                        ORDER BY c.createdAt DESC
                        """)
        List<PostComment> findRecentOrderCommentsByAuthorName(
                        @Param("salePostId") String salePostId,
                        @Param("authorName") String authorName);

        @Query("""
                        SELECT c
                        FROM PostComment c
                        LEFT JOIN FETCH c.salePost sp
                        LEFT JOIN FETCH sp.product p
                        LEFT JOIN FETCH p.category
                        LEFT JOIN FETCH c.draftOrder o
                        LEFT JOIN FETCH c.parentComment pc
                        WHERE c.id = :id
                        """)
        Optional<PostComment> findWithDetailsById(@Param("id") String id);

        @Query(value = """
                        SELECT c
                        FROM PostComment c
                        LEFT JOIN FETCH c.salePost sp
                        LEFT JOIN FETCH c.draftOrder o
                        LEFT JOIN FETCH c.parentComment pc
                        WHERE sp.id = :salePostId
                          AND (:replyStatus IS NULL OR c.replyStatus = :replyStatus)
                          AND (:intent IS NULL OR c.intent = :intent)
                        ORDER BY c.createdAt DESC
                        """, countQuery = """
                        SELECT COUNT(c)
                        FROM PostComment c
                        WHERE c.salePost.id = :salePostId
                          AND (:replyStatus IS NULL OR c.replyStatus = :replyStatus)
                          AND (:intent IS NULL OR c.intent = :intent)
                        """)
        Page<PostComment> findBySalePostIdFiltered(
                        @Param("salePostId") String salePostId,
                        @Param("replyStatus") CommentReplyStatus replyStatus,
                        @Param("intent") CommentIntent intent,
                        Pageable pageable);

        long countBySalePostId(String salePostId);

        @Query("""
                        SELECT c.salePost.id, COUNT(c)
                        FROM PostComment c
                        WHERE c.salePost.id IN :postIds
                        GROUP BY c.salePost.id
                        """)
        List<Object[]> countBySalePostIds(@Param("postIds") List<String> postIds);

        @Query("""
                        SELECT c.salePost.id, COUNT(c)
                        FROM PostComment c
                        WHERE c.salePost.id IN :postIds
                          AND c.replyStatus IN :pendingStatuses
                        GROUP BY c.salePost.id
                        """)
        List<Object[]> countPendingBySalePostIds(
                        @Param("postIds") List<String> postIds,
                        @Param("pendingStatuses") List<CommentReplyStatus> pendingStatuses);

        @Query("""
                        SELECT c.salePost.id, COUNT(c)
                        FROM PostComment c
                        WHERE c.salePost.id IN :postIds
                          AND c.draftOrder IS NOT NULL
                        GROUP BY c.salePost.id
                        """)
        List<Object[]> countOrderCommentsBySalePostIds(@Param("postIds") List<String> postIds);

        @Query("""
                        SELECT COUNT(c)
                        FROM PostComment c
                        WHERE c.salePost.id = :salePostId
                          AND c.replyStatus IN :pendingStatuses
                        """)
        long countPendingBySalePostId(
                        @Param("salePostId") String salePostId,
                        @Param("pendingStatuses") List<CommentReplyStatus> pendingStatuses);

        @Query("""
                        SELECT COUNT(c)
                        FROM PostComment c
                        WHERE c.salePost.id = :salePostId
                          AND c.draftOrder IS NOT NULL
                        """)
        long countOrderCommentsBySalePostId(@Param("salePostId") String salePostId);

        @Modifying(flushAutomatically = true, clearAutomatically = true)
        @Query("""
                        UPDATE PostComment c
                        SET c.parentComment = NULL
                        WHERE c.salePost.id = :salePostId
                          AND c.parentComment IS NOT NULL
                        """)
        void clearParentLinksBySalePostId(@Param("salePostId") String salePostId);

        @Modifying(clearAutomatically = true)
        @Query("DELETE FROM PostComment c WHERE c.salePost.id = :salePostId")
        void deleteAllBySalePostId(@Param("salePostId") String salePostId);
}
