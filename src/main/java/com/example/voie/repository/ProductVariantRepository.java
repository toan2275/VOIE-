package com.example.voie.repository;

import com.example.voie.entity.ProductVariant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProductVariantRepository extends JpaRepository<ProductVariant, String> {
    List<ProductVariant> findByProduct_Id(String productId);
    Optional<ProductVariant> findByVariantSkuIgnoreCase(String variantSku);
}
