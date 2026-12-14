package com.example.voie.repository;

import com.example.voie.entity.Customer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, String> {

    Optional<Customer> findByPhone(String phone);

    @Query("""
            SELECT c
            FROM Customer c
            WHERE (:keyword IS NULL OR :keyword = ''
                   OR LOWER(COALESCE(c.fullName, '')) LIKE LOWER(CONCAT('%', :keyword, '%'))
                   OR c.phone LIKE CONCAT('%', :keyword, '%')
                   OR LOWER(c.customerCode) LIKE LOWER(CONCAT('%', :keyword, '%')))
            ORDER BY c.totalOrders DESC, c.updatedAt DESC
            """)
    Page<Customer> searchCustomers(@Param("keyword") String keyword, Pageable pageable);
}
