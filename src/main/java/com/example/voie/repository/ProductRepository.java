package com.example.voie.repository;

import com.example.voie.entity.Product;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductRepository extends JpaRepository<Product, String> {

    @Query("""
            SELECT p
            FROM Product p
            JOIN FETCH p.category c
            WHERE UPPER(p.sku) = UPPER(:sku)
            """)
    Optional<Product> findBySkuWithCategory(@Param("sku") String sku);

    @Query("""
            SELECT p
            FROM Product p
            JOIN FETCH p.category c
            WHERE p.active = TRUE
            ORDER BY p.sku ASC
            """)
    List<Product> findAllActiveWithCategory();

    @Query("""
            SELECT p
            FROM Product p
            JOIN FETCH p.category c
            ORDER BY p.sku ASC
            """)
    List<Product> findAllWithCategory();

    List<Product> findBySkuStartingWithIgnoreCase(String skuPrefix);

    @Query(value = """
            SELECT p
            FROM Product p
            JOIN FETCH p.category c
            WHERE p.active = TRUE
              AND (:categoryCode IS NULL OR :categoryCode = '' OR UPPER(c.categoryCode) = UPPER(:categoryCode))
              AND (:keyword IS NULL OR :keyword = ''
                   OR LOWER(p.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(p.sku) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(COALESCE(p.aliasesJson, '')) LIKE LOWER(CONCAT('%', :keyword, '%')))
            """,
            countQuery = """
            SELECT COUNT(p)
            FROM Product p
            JOIN p.category c
            WHERE p.active = TRUE
              AND (:categoryCode IS NULL OR :categoryCode = '' OR UPPER(c.categoryCode) = UPPER(:categoryCode))
              AND (:keyword IS NULL OR :keyword = ''
                   OR LOWER(p.name) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(p.sku) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR LOWER(COALESCE(p.aliasesJson, '')) LIKE LOWER(CONCAT('%', :keyword, '%')))
            """)
    Page<Product> searchActiveProducts(@Param("categoryCode") String categoryCode,
                                       @Param("keyword") String keyword,
                                       Pageable pageable);
}
