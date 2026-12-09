package com.example.voie.repository;

import com.example.voie.entity.SalePost;
import com.example.voie.entity.enums.PostPlatform;
import com.example.voie.entity.enums.PostStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface SalePostRepository extends JpaRepository<SalePost, String> {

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

    @Query(value = """
            SELECT sp
            FROM SalePost sp
            LEFT JOIN FETCH sp.product p
            LEFT JOIN FETCH p.category
            WHERE (:status IS NULL OR sp.status = :status)
              AND (:platform IS NULL OR sp.platform = :platform)
            ORDER BY sp.createdAt DESC
            """,
            countQuery = """
            SELECT COUNT(sp)
            FROM SalePost sp
            WHERE (:status IS NULL OR sp.status = :status)
              AND (:platform IS NULL OR sp.platform = :platform)
            """)
    Page<SalePost> findFiltered(
            @Param("status") PostStatus status,
            @Param("platform") PostPlatform platform,
            Pageable pageable);
}
