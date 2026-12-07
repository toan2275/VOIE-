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
@Table(name = "customers")
@Getter
@Setter
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class Customer extends BaseEntity {

    @Column(name = "customer_code", nullable = false, unique = true, length = 32)
    private String customerCode;

    @Column(name = "full_name", length = 120)
    private String fullName;

    @Column(name = "phone", nullable = false, unique = true, length = 30)
    private String phone;

    @Column(name = "email", length = 120)
    private String email;

    @Column(name = "default_address", length = 500)
    private String defaultAddress;

    @Column(name = "tier", nullable = false, length = 30)
    @Builder.Default
    private String tier = "STANDARD";

    @Column(name = "total_orders", nullable = false)
    @Builder.Default
    private Integer totalOrders = 0;

    @Column(name = "note", length = 1000)
    private String note;
}
