package com.example.voie.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
@EqualsAndHashCode
public class AccountRoleId implements Serializable {

    @Column(name = "account_id", nullable = false, length = 36, columnDefinition = "char(36)")
    private String accountId;

    @Column(name = "role_id", nullable = false, length = 36, columnDefinition = "char(36)")
    private String roleId;
}
