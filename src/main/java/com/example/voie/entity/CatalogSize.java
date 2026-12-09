package com.example.voie.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "catalog_sizes")
@Getter
@Setter
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class CatalogSize extends BaseEntity {

    @Column(name = "code", nullable = false, unique = true, length = 30)
    private String code;

    @Column(name = "aliases_json", length = 1000)
    private String aliasesJson;

    @Column(name = "is_ambiguous", nullable = false)
    @Builder.Default
    private Boolean ambiguous = false;

    @Column(name = "ambiguous_reason", length = 255)
    private String ambiguousReason;
}
