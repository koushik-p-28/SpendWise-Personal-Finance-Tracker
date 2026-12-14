package com.spendwise.entity;

import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "categories",
       indexes = @Index(name = "idx_categories_user_id", columnList = "user_id"))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Category {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /**
     * NULL  → system category (visible to all users, cannot be edited/deleted by anyone).
     * non-NULL → user's custom category (owned by that user).
     */
    @Column(name = "user_id")   // nullable
    private Long userId;

    @Column(nullable = false, length = 255)
    private String name;

    @Column(nullable = false, length = 50)
    @Builder.Default
    private String icon = "📁";

    @Column(nullable = false, length = 20)
    @Builder.Default
    private String color = "#737373";
}
