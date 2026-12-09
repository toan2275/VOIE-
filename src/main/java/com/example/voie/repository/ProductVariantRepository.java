package com.example.voie.repository;

import com.example.voie.entity.ProductVariant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ProductVariantRepository extends JpaRepository<ProductVariant, String> {

    List<ProductVariant> findByProduct_IdOrderByVariantSkuAsc(String productId);

    Optional<ProductVariant> findByVariantSkuIgnoreCase(String variantSku);

    Optional<ProductVariant> findByProduct_IdAndColorCodeIgnoreCaseAndSizeCodeIgnoreCase(
            String productId,
            String colorCode,
            String sizeCode
    );

    boolean existsByColorCodeIgnoreCase(String colorCode);

    boolean existsBySizeCodeIgnoreCase(String sizeCode);
}
