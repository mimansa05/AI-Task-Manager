package com.aitaskmanager.adapters.out.persistence.entity;

import com.aitaskmanager.domain.board.Category;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "category")
public class CategoryEntity {

    @Id
    private UUID id;

    @Column(name = "owner_id", nullable = false)
    private UUID ownerId;

    @Column(name = "name", nullable = false, length = 60)
    private String name;

    @Column(name = "normalized_name", nullable = false, length = 60)
    private String normalizedName;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected CategoryEntity() {
    }

    public static CategoryEntity fromDomain(Category category) {
        CategoryEntity entity = new CategoryEntity();
        entity.id = category.id();
        entity.ownerId = category.ownerId();
        entity.name = category.name();
        entity.normalizedName = category.normalizedName();
        entity.createdAt = category.createdAt();
        entity.updatedAt = category.updatedAt();
        return entity;
    }

    public Category toDomain() {
        return new Category(id, ownerId, name, normalizedName, createdAt, updatedAt);
    }
}
