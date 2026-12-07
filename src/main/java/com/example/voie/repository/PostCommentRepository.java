package com.example.voie.repository;

import com.example.voie.entity.PostComment;
import com.example.voie.entity.enums.CommentIntent;
import com.example.voie.entity.enums.CommentReplyStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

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
}
