package com.aitaskmanager.adapters.out.persistence;

import com.aitaskmanager.adapters.out.persistence.entity.CategoryEntity;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface SpringDataCategoryRepository extends JpaRepository<CategoryEntity, UUID> {

    Optional<CategoryEntity> findByIdAndOwnerId(UUID id, UUID ownerId);

    Optional<CategoryEntity> findByOwnerIdAndNormalizedName(UUID ownerId, String normalizedName);

    List<CategoryEntity> findAllByOwnerIdOrderByNameAsc(UUID ownerId);

    @Modifying
    @Query("delete from CategoryEntity c where c.id = :id and c.ownerId = :ownerId")
    int deleteByIdAndOwnerId(@Param("id") UUID id, @Param("ownerId") UUID ownerId);
}
