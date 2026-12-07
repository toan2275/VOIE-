package com.example.voie.entity;

import com.example.voie.entity.enums.PostPlatform;
import com.example.voie.entity.enums.PostStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.experimental.SuperBuilder;

@Entity
@Table(name = "sale_posts")
@Getter
@Setter
@SuperBuilder
@AllArgsConstructor
@NoArgsConstructor
public class SalePost extends BaseEntity {

    @Column(name = "post_code", nullable = false, unique = true, length = 32)
    private String postCode;

    @Column(name = "external_post_id", unique = true, length = 100)
    private String externalPostId;

    @Enumerated(EnumType.STRING)
    @Column(name = "platform", nullable = false, length = 30)
    @Builder.Default
    private PostPlatform platform = PostPlatform.INTERNAL;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id")
    private Product product;

    @Column(name = "title", nullable = false, length = 200)
    private String title;

    @Column(name = "content", nullable = false, length = 4000)
    private String content;

    @Column(name = "price_vnd")
    private Integer priceVnd;

    @Column(name = "auto_reply_enabled", nullable = false)
    @Builder.Default
    private Boolean autoReplyEnabled = true;

    @Column(name = "auto_create_order_enabled", nullable = false)
    @Builder.Default
    private Boolean autoCreateOrderEnabled = true;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    @Builder.Default
    private PostStatus status = PostStatus.PUBLISHED;
}
